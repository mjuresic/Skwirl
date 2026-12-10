package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.data.weather.openmeteo.sendingEachCallOnce
import com.mobile.skwirl.core.domain.journey.RoadStructure
import com.mobile.skwirl.core.domain.journey.RoadStructureSource
import com.mobile.skwirl.core.domain.journey.Route
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.POST
import java.io.IOException
import java.time.Duration
import kotlin.time.TimeSource

private const val VALHALLA_BASE_URL = "https://valhalla1.openstreetmap.de/"
private const val CALL_TIMEOUT_SECONDS = 20L

/** The FOSSGIS server traces at most 200 km per request; a margin keeps map-matching slack inside the limit. */
internal const val TRACE_CHUNK_METERS = 190_000.0

/** Ten chunks is about 1,900 km: longer trips report "unknown" rather than hammer a volunteer-run server. */
internal const val MAX_TRACE_CHUNKS = 10

/** FOSSGIS usage policy: one request per second at most. */
internal val VALHALLA_MIN_REQUEST_INTERVAL: Duration = Duration.ofSeconds(1)

internal interface ValhallaApi {
    @POST("trace_attributes")
    suspend fun traceAttributes(
        @Body body: RequestBody,
    ): Response<ResponseBody>
}

@Serializable
private class TraceRequest(
    @SerialName("encoded_polyline") val encodedPolyline: String,
    val costing: String = "auto",
    @SerialName("shape_match") val shapeMatch: String = "map_snap",
    val filters: TraceFilters = TraceFilters(),
)

@Serializable
private class TraceFilters(
    val attributes: List<String> = listOf("edge.bridge", "edge.tunnel", "edge.length", "edge.names"),
    val action: String = "include",
)

@Serializable
private class TraceResponse(
    val edges: List<TraceEdge>,
)

@Serializable
private class TraceEdge(
    val length: Double,
    val bridge: Boolean = false,
    val tunnel: Boolean = false,
    val names: List<String> = emptyList(),
)

/**
 * Long bridges and tunnels along a route from OpenStreetMap, map-matched by the FOSSGIS Valhalla server (ADR-0016).
 * One request per 190 km of route, spaced a second apart. Only the route's own vertices are sent, as an encoded line:
 * no place names, device or user data. Any failure makes the whole answer null (unknown), never an empty "none".
 */
internal class ValhallaRoadStructures(
    private val api: ValhallaApi,
    private val ioDispatcher: CoroutineDispatcher,
    private val minRequestInterval: Duration = VALHALLA_MIN_REQUEST_INTERVAL,
) : RoadStructureSource {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    private val gate = Mutex()
    private var lastRequest: TimeSource.Monotonic.ValueTimeMark? = null

    override suspend fun structuresAlong(route: Route): List<RoadStructure>? =
        withContext(ioDispatcher) {
            val chunks = routeChunks(route, TRACE_CHUNK_METERS)
            if (chunks.size > MAX_TRACE_CHUNKS) return@withContext null
            val pieces = mutableListOf<RoadStructure>()
            for (chunk in chunks) {
                pieces += trace(chunk) ?: return@withContext null
            }
            mergeStructures(pieces)
        }

    private suspend fun trace(chunk: RouteChunk): List<RoadStructure>? {
        val body = json.encodeToString(TraceRequest(encodePolyline6(chunk.vertices))).toRequestBody(JSON_MEDIA_TYPE)
        return try {
            val response = spaced { api.traceAttributes(body) }
            response.body()?.use { if (response.isSuccessful) parse(chunk, it.string()) else null }.also {
                response.errorBody()?.close()
            }
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            null
        }
    }

    private fun parse(
        chunk: RouteChunk,
        body: String,
    ): List<RoadStructure>? =
        try {
            val edges = json.decodeFromString<TraceResponse>(body).edges
            chunkStructures(chunk, edges.map { StructureEdge(it.length, it.bridge, it.tunnel, it.names) })
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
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

    companion object {
        private val JSON_MEDIA_TYPE = "application/json".toMediaType()

        fun create(
            ioDispatcher: CoroutineDispatcher,
            baseUrl: HttpUrl = VALHALLA_BASE_URL.toHttpUrl(),
            httpClient: OkHttpClient = OkHttpClient.Builder().callTimeout(Duration.ofSeconds(CALL_TIMEOUT_SECONDS)).build(),
            minRequestInterval: Duration = VALHALLA_MIN_REQUEST_INTERVAL,
        ): ValhallaRoadStructures {
            // A generic product name only, as the FOSSGIS policy asks for a valid User-Agent.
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
            val api =
                Retrofit
                    .Builder()
                    .baseUrl(baseUrl)
                    .client(client.sendingEachCallOnce())
                    .build()
                    .create(ValhallaApi::class.java)
            return ValhallaRoadStructures(api, ioDispatcher, minRequestInterval)
        }
    }
}
