package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.data.weather.openmeteo.RETRY_AFTER
import com.mobile.skwirl.core.data.weather.openmeteo.parseRetryAfter
import com.mobile.skwirl.core.data.weather.openmeteo.sendingEachCallOnce
import com.mobile.skwirl.core.domain.journey.ProvidedRoute
import com.mobile.skwirl.core.domain.journey.RoutePoint
import com.mobile.skwirl.core.domain.journey.RouteProvider
import com.mobile.skwirl.core.domain.journey.RouteProviderError
import com.mobile.skwirl.core.domain.journey.RouteSource
import com.mobile.skwirl.core.domain.result.DomainResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.io.InterruptedIOException
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import kotlin.time.TimeSource

private const val MAPBOX_BASE_URL = "https://api.mapbox.com/"
private const val OSRM_BASE_URL = "https://router.project-osrm.org/"

// Steps carry each road's name and number (V-011); their own geometry is unused.
private const val ROUTE_QUERY = "geometries=geojson&overview=full&annotations=distance,duration&steps=true"
private const val MAX_WAYPOINTS = 25
private const val HTTP_BAD_REQUEST = 400
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_FORBIDDEN = 403
private const val HTTP_UNPROCESSABLE = 422
private const val HTTP_TOO_MANY_REQUESTS = 429
private const val CALL_TIMEOUT_SECONDS = 20L

/** A generic product name only: no device, user or location data (OSRM demo server policy asks for a User-Agent). */
internal const val ROUTING_USER_AGENT = "Skwirl-Android"

/** The OSRM demo server allows at most one request per second. */
internal val OSRM_MIN_REQUEST_INTERVAL: Duration = Duration.ofSeconds(1)

internal interface MapboxDirectionsApi {
    // driving-traffic adds live incidents to each leg (V-012); it accepts the same 25 coordinates as driving.
    @GET("directions/v5/mapbox/driving-traffic/{points}?$ROUTE_QUERY")
    suspend fun drivingRoute(
        @Path("points") points: String,
        @Query("access_token") accessToken: String,
    ): Response<ResponseBody>
}

internal interface OsrmRouteApi {
    @GET("route/v1/driving/{points}?$ROUTE_QUERY")
    suspend fun drivingRoute(
        @Path("points") points: String,
    ): Response<ResponseBody>
}

/**
 * Both Mapbox Directions v5 and OSRM return the same `code`/`routes`/`waypoints` shape for these parameters, so they
 * share request validation, error mapping and [DirectionsParser]. Only the endpoint and attribution differ.
 */
private class DirectionsRouteProvider(
    private val source: RouteSource,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
    private val minRequestInterval: Duration,
    private val fetch: suspend (path: String) -> Response<ResponseBody>,
) : RouteProvider {
    private val gate = Mutex()
    private var lastRequest: TimeSource.Monotonic.ValueTimeMark? = null

    override suspend fun route(points: List<RoutePoint>): DomainResult<ProvidedRoute, RouteProviderError> =
        withContext(ioDispatcher) {
            val waypoints = points.toList()
            if (!validRequest(waypoints)) return@withContext DomainResult.Failure(RouteProviderError.InvalidRequest)

            try {
                val path = waypoints.joinToString(";") { "${decimal(it.longitude)},${decimal(it.latitude)}" }
                val response = spaced { fetch(path) }
                if (response.isSuccessful) {
                    DirectionsParser.parse(response.body()?.string().orEmpty(), waypoints.size, source)
                } else {
                    DomainResult.Failure(httpError(response, waypoints.size))
                }
            } catch (_: InterruptedIOException) {
                currentCoroutineContext().ensureActive()
                DomainResult.Failure(RouteProviderError.Timeout)
            } catch (_: IOException) {
                currentCoroutineContext().ensureActive()
                DomainResult.Failure(RouteProviderError.Connection)
            }
        }

    private suspend fun <T> spaced(block: suspend () -> T): T =
        gate.withLock {
            lastRequest?.let { mark ->
                val wait = minRequestInterval.toMillis() - mark.elapsedNow().inWholeMilliseconds
                if (wait > 0) delay(wait)
            }
            try {
                block()
            } finally {
                lastRequest = TimeSource.Monotonic.markNow()
            }
        }

    private fun validRequest(points: List<RoutePoint>): Boolean =
        points.size in 2..MAX_WAYPOINTS && points.first() != points.last() && points.zipWithNext().none { (a, b) -> a == b }

    private fun decimal(value: Double): String = BigDecimal.valueOf(value).toPlainString()

    private fun httpError(
        response: Response<ResponseBody>,
        waypoints: Int,
    ): RouteProviderError {
        val body = response.errorBody()
        return when (val status = response.code()) {
            HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> {
                RouteProviderError.Unauthorized
            }

            HTTP_UNPROCESSABLE -> {
                RouteProviderError.InvalidRequest
            }

            // OSRM reports NoRoute, NoSegment and InvalidQuery as 400 with a Directions-style code.
            HTTP_BAD_REQUEST -> {
                DirectionsParser
                    .parse(body?.string().orEmpty(), waypoints, source)
                    .errorOrNull()
                    ?.takeIf { it == RouteProviderError.NoRoute || it == RouteProviderError.InvalidRequest }
                    ?: RouteProviderError.Http(status)
            }

            HTTP_TOO_MANY_REQUESTS -> {
                RouteProviderError.RateLimited(parseRetryAfter(response.headers()[RETRY_AFTER], clock.instant()))
            }

            else -> {
                RouteProviderError.Http(status)
            }
        }.also { body?.close() }
    }
}

// Directions URLs contain coordinates in the path. Each provider uses a dedicated client with no logging.
private fun routingClient(): OkHttpClient =
    OkHttpClient
        .Builder()
        .callTimeout(Duration.ofSeconds(CALL_TIMEOUT_SECONDS))
        .build()

private inline fun <reified T> retrofit(
    baseUrl: HttpUrl,
    httpClient: OkHttpClient,
): T =
    Retrofit
        .Builder()
        .baseUrl(baseUrl)
        .client(httpClient.sendingEachCallOnce())
        .build()
        .create(T::class.java)

internal object MapboxRouteProvider {
    fun create(
        token: String,
        ioDispatcher: CoroutineDispatcher,
        clock: Clock,
        baseUrl: HttpUrl = MAPBOX_BASE_URL.toHttpUrl(),
        httpClient: OkHttpClient = routingClient(),
    ): RouteProvider {
        val api = retrofit<MapboxDirectionsApi>(baseUrl, httpClient)
        return DirectionsRouteProvider(RouteSource.MAPBOX_DIRECTIONS, ioDispatcher, clock, Duration.ZERO) {
            api.drivingRoute(it, token)
        }
    }
}

/** Keyless routing on the public OSRM demo server (ADR-0014): light use, one request per second, no SLA. */
internal object OsrmRouteProvider {
    fun create(
        ioDispatcher: CoroutineDispatcher,
        clock: Clock,
        baseUrl: HttpUrl = OSRM_BASE_URL.toHttpUrl(),
        httpClient: OkHttpClient = routingClient(),
        minRequestInterval: Duration = OSRM_MIN_REQUEST_INTERVAL,
    ): RouteProvider {
        val client =
            httpClient
                .newBuilder()
                .addInterceptor { chain ->
                    chain.proceed(
                        chain
                            .request()
                            .newBuilder()
                            .header("User-Agent", ROUTING_USER_AGENT)
                            .build(),
                    )
                }.build()
        val api = retrofit<OsrmRouteApi>(baseUrl, client)
        return DirectionsRouteProvider(RouteSource.OSRM, ioDispatcher, clock, minRequestInterval) { api.drivingRoute(it) }
    }
}
