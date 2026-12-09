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
import kotlinx.coroutines.ensureActive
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

private const val MAPBOX_BASE_URL = "https://api.mapbox.com/"
private const val MAX_WAYPOINTS = 25
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_FORBIDDEN = 403
private const val HTTP_UNPROCESSABLE = 422
private const val HTTP_TOO_MANY_REQUESTS = 429
private const val CALL_TIMEOUT_SECONDS = 20L

internal interface MapboxDirectionsApi {
    @GET("directions/v5/mapbox/driving/{points}?geometries=geojson&overview=full&annotations=distance,duration")
    suspend fun drivingRoute(
        @Path("points") points: String,
        @Query("access_token") accessToken: String,
    ): Response<ResponseBody>
}

internal class MapboxRouteProvider private constructor(
    private val api: MapboxDirectionsApi,
    private val accessToken: String,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
) : RouteProvider {
    override suspend fun route(points: List<RoutePoint>): DomainResult<ProvidedRoute, RouteProviderError> =
        withContext(ioDispatcher) {
            val waypoints = points.toList()
            if (!validRequest(waypoints)) return@withContext DomainResult.Failure(RouteProviderError.InvalidRequest)

            try {
                val path = waypoints.joinToString(";") { "${decimal(it.longitude)},${decimal(it.latitude)}" }
                val response = api.drivingRoute(path, accessToken)
                if (response.isSuccessful) {
                    DirectionsParser.parse(response.body()?.string().orEmpty(), waypoints.size, RouteSource.MAPBOX_DIRECTIONS)
                } else {
                    response.errorBody()?.close()
                    DomainResult.Failure(httpError(response))
                }
            } catch (_: InterruptedIOException) {
                currentCoroutineContext().ensureActive()
                DomainResult.Failure(RouteProviderError.Timeout)
            } catch (_: IOException) {
                currentCoroutineContext().ensureActive()
                DomainResult.Failure(RouteProviderError.Connection)
            }
        }

    private fun validRequest(points: List<RoutePoint>): Boolean =
        points.size in 2..MAX_WAYPOINTS && points.first() != points.last() && points.zipWithNext().none { (a, b) -> a == b }

    private fun decimal(value: Double): String = BigDecimal.valueOf(value).toPlainString()

    private fun httpError(response: Response<ResponseBody>): RouteProviderError =
        when (val status = response.code()) {
            HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> RouteProviderError.Unauthorized
            HTTP_UNPROCESSABLE -> RouteProviderError.InvalidRequest
            HTTP_TOO_MANY_REQUESTS -> RouteProviderError.RateLimited(parseRetryAfter(response.headers()[RETRY_AFTER], clock.instant()))
            else -> RouteProviderError.Http(status)
        }

    companion object {
        fun create(
            token: String,
            ioDispatcher: CoroutineDispatcher,
            clock: Clock,
            baseUrl: HttpUrl = MAPBOX_BASE_URL.toHttpUrl(),
            // Directions URLs contain coordinates in the path. Use a dedicated client with no logging.
            httpClient: OkHttpClient =
                OkHttpClient
                    .Builder()
                    .callTimeout(Duration.ofSeconds(CALL_TIMEOUT_SECONDS))
                    .build(),
        ): RouteProvider {
            val retrofit =
                Retrofit
                    .Builder()
                    .baseUrl(baseUrl)
                    .client(httpClient.sendingEachCallOnce())
                    .build()
            return MapboxRouteProvider(retrofit.create(MapboxDirectionsApi::class.java), token, ioDispatcher, clock)
        }
    }
}
