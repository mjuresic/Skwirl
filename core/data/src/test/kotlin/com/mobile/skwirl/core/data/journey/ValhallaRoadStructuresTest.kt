package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.domain.journey.RoadStructure
import com.mobile.skwirl.core.domain.journey.RoadStructureKind
import com.mobile.skwirl.core.domain.journey.Route
import com.mobile.skwirl.core.domain.journey.RouteLeg
import com.mobile.skwirl.core.domain.journey.RoutePoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.util.concurrent.TimeUnit

class ValhallaRoadStructuresTest {
    private val server = MockWebServer()
    private val http = OkHttpClient.Builder().callTimeout(Duration.ofSeconds(5)).build()

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
        http.dispatcher.executorService.shutdown()
        http.connectionPool.evictAll()
    }

    @Test
    fun `long bridges and tunnels come back named and placed, short ones and road numbers are dropped`() =
        runBlocking {
            enqueue(200, fixture())
            val route = route(listOf(point(45.0256, 14.5753), point(45.2392, 14.6334)), 50_600.0)

            val structures = source().structuresAlong(route)
            val request = requireNotNull(server.takeRequest(1, TimeUnit.SECONDS))

            assertEquals("POST", request.method)
            assertEquals("/trace_attributes", request.url.encodedPath)
            assertEquals(ROUTING_USER_AGENT, request.headers["User-Agent"])
            val body = Json.parseToJsonElement(requireNotNull(request.body).utf8()).jsonObject
            assertEquals("map_snap", body.getValue("shape_match").jsonPrimitive.content)
            assertEquals(route.vertices.map { it.point }, decodePolyline6(body.getValue("encoded_polyline").jsonPrimitive.content))
            assertEquals(
                listOf(
                    // Two edges of the same bridge are one bridge; "D102" is the road, not the bridge's name.
                    RoadStructure(RoadStructureKind.BRIDGE, 25_000.0, 26_334.0, "Krčki most"),
                    RoadStructure(RoadStructureKind.TUNNEL, 41_534.0, 43_668.0, "Tuhobić"),
                    RoadStructure(RoadStructureKind.BRIDGE, 43_668.0, 44_268.0, null),
                ),
                structures?.map { it.rounded() },
            )
        }

    @Test
    fun `a failed or unreadable trace is unknown, never an empty road`() =
        runBlocking {
            val route = route(listOf(point(45.0256, 14.5753), point(45.2392, 14.6334)), 50_600.0)
            enqueue(400, """{"error_code":154,"error":"Path distance exceeds the max distance limit"}""")
            assertNull(source().structuresAlong(route))
            enqueue(200, """{"edges":"nope"}""")
            assertNull(source().structuresAlong(route))
            enqueue(200, """{"edges":[]}""")
            assertNull(source().structuresAlong(route))
        }

    @Test
    fun `a long route is traced in slices that share their ends, and a very long one is not traced at all`() =
        runBlocking {
            // 400 km in 100 km segments: a slice ends at its last vertex within 190 km, so four slices.
            val points = (0..4).map { point(45.0 + it, 15.0) }
            val route = route(points, 100_000.0)
            val chunks = routeChunks(route, TRACE_CHUNK_METERS)
            assertEquals(
                listOf(0.0 to 100_000.0, 100_000.0 to 200_000.0, 200_000.0 to 300_000.0, 300_000.0 to 400_000.0),
                chunks.map { it.startMeters to it.endMeters },
            )

            repeat(chunks.size) { enqueue(200, """{"edges":[{"length":100.0}]}""") }
            assertEquals(emptyList<RoadStructure>(), source().structuresAlong(route))
            assertEquals(chunks.size, server.requestCount)

            val tooLong = route((0..MAX_TRACE_CHUNKS + 1).map { point(40.0 + it * 0.5, 15.0) }, 150_000.0)
            assertNull(source().structuresAlong(tooLong))
            assertEquals(chunks.size, server.requestCount)
        }

    @Test
    fun `pieces of one bridge across a slice boundary join, a different bridge does not`() {
        val pieces =
            listOf(
                RoadStructure(RoadStructureKind.BRIDGE, 100.0, 400.0, null),
                RoadStructure(RoadStructureKind.BRIDGE, 420.0, 700.0, "Most"),
                RoadStructure(RoadStructureKind.BRIDGE, 800.0, 1_400.0, "Drugi"),
                RoadStructure(RoadStructureKind.TUNNEL, 1_400.0, 1_800.0, "Kratki"),
            )
        assertEquals(
            listOf(
                RoadStructure(RoadStructureKind.BRIDGE, 100.0, 700.0, "Most"),
                RoadStructure(RoadStructureKind.BRIDGE, 800.0, 1_400.0, "Drugi"),
            ),
            mergeStructures(pieces),
        )
    }

    private fun source() = ValhallaRoadStructures.create(Dispatchers.IO, server.url("/"), http, minRequestInterval = Duration.ZERO)

    private fun RoadStructure.rounded() =
        copy(startMeters = Math.round(startMeters).toDouble(), endMeters = Math.round(endMeters).toDouble())

    private fun point(
        latitude: Double,
        longitude: Double,
    ) = requireNotNull(RoutePoint.create(latitude, longitude).getOrNull())

    private fun route(
        points: List<RoutePoint>,
        segmentMeters: Double,
    ): Route {
        val segments = points.size - 1
        val leg = RouteLeg(points, List(segments) { segmentMeters }, List(segments) { segmentMeters / 25 })
        return requireNotNull(Route.create(listOf(leg)).getOrNull())
    }

    private fun enqueue(
        code: Int,
        body: String,
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .body(body)
            .build(),
    )

    private fun fixture(): String =
        requireNotNull(javaClass.getResourceAsStream("/journey/valhalla-trace-krk.json")).bufferedReader().use { it.readText() }

    /** The reference decoder for Google's polyline algorithm, at six decimals. */
    private fun decodePolyline6(encoded: String): List<RoutePoint> {
        val values = mutableListOf<Long>()
        var index = 0
        while (index < encoded.length) {
            var result = 0L
            var shift = 0
            do {
                val byte = encoded[index++].code - 63
                result = result or ((byte and 0x1f).toLong() shl shift)
                shift += 5
            } while (byte >= 0x20)
            values += if (result and 1L == 1L) (result shr 1).inv() else result shr 1
        }
        var latitude = 0L
        var longitude = 0L
        return values.chunked(2).map { (dLat, dLon) ->
            latitude += dLat
            longitude += dLon
            point(latitude / 1e6, longitude / 1e6)
        }
    }
}
