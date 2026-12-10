package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.domain.journey.RoadIncident
import com.mobile.skwirl.core.domain.journey.RoadIncidentKind
import com.mobile.skwirl.core.domain.journey.RouteProviderError
import com.mobile.skwirl.core.domain.journey.RouteSource
import com.mobile.skwirl.core.domain.place.Coordinates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.util.concurrent.TimeUnit

class MapboxDirectionsTest {
    private val server = MockWebServer()
    private val http = OkHttpClient.Builder().callTimeout(Duration.ofSeconds(5)).build()
    private val points = listOf(Coordinates.of(45.0256, 14.5753), Coordinates.of(45.4929, 15.5553), Coordinates.of(45.815, 15.9819))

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
    fun `request uses lon lat order and response preserves route and snapped stops`() =
        runBlocking {
            enqueue(200, fixture("krk-karlovac-zagreb"))

            val result = requireNotNull(provider().route(points).getOrNull())
            val request = requireNotNull(server.takeRequest(1, TimeUnit.SECONDS))

            assertEquals("GET", request.method)
            assertEquals("/directions/v5/mapbox/driving-traffic/14.5753,45.0256;15.5553,45.4929;15.9819,45.815", request.url.encodedPath)
            assertEquals("geojson", request.url.queryParameter("geometries"))
            assertEquals("full", request.url.queryParameter("overview"))
            assertEquals("distance,duration", request.url.queryParameter("annotations"))
            assertEquals(TEST_TOKEN, request.url.queryParameter("access_token"))
            assertEquals(RouteSource.MAPBOX_DIRECTIONS, result.source)
            assertEquals(Coordinates.of(45.02565, 14.57535), result.snappedWaypoints.first())
            assertEquals(points.drop(1), result.snappedWaypoints.drop(1))
            assertEquals(listOf(2, 4), result.route.legEndIndices)
            assertEquals(204_000.0, result.route.totalMeters, 0.0)
            assertEquals(8_900.0, result.route.totalDriveSeconds, 0.0)
            assertEquals(40_000.0, result.route.vertices[1].distanceMeters, 0.0)
            assertEquals(2_500.0, result.route.vertices[1].driveSeconds, 0.0)
            assertFalse(result.route.degradedEta)
            // Live traffic answered and reported nothing: empty, not unknown.
            assertEquals(emptyList<RoadIncident>(), result.incidents)
        }

    @Test
    fun `live incidents are placed on the route by their leg vertices in route order`() =
        runBlocking {
            enqueue(200, fixture("krk-karlovac-zagreb-incidents"))

            val incidents = requireNotNull(provider().route(points).getOrNull()).incidents

            assertEquals(
                listOf(
                    // "closed" wins over the type; a blank description is no description.
                    RoadIncident(RoadIncidentKind.CLOSED, 0.0, 40_000.0, null),
                    RoadIncident(RoadIncidentKind.WORKS, 40_000.0, 150_000.0, "Roadworks"),
                    // The second leg starts at 150 km; an index past the leg end stops at the leg end.
                    RoadIncident(RoadIncidentKind.RESTRICTED, 180_000.0, 204_000.0, "Right lane closed"),
                ),
                incidents,
            )
        }

    @Test
    fun `missing intermediate leg annotations preserve leg totals and degrade ETA`() =
        runBlocking {
            enqueue(200, fixture("krk-karlovac-zagreb-missing-annotation"))

            val route = requireNotNull(provider().route(points).getOrNull()).route
            assertTrue(route.degradedEta)
            assertEquals(listOf(2, 4), route.legEndIndices)
            assertEquals(150_000.0, route.vertices[2].distanceMeters, 0.0)
            assertEquals(6_500.0, route.vertices[2].driveSeconds, 0.0)
            assertEquals(204_000.0, route.totalMeters, 0.0)
            assertEquals(8_900.0, route.totalDriveSeconds, 0.0)
        }

    @Test
    fun `inconsistent annotations are an invalid response rather than an approximation`() =
        runBlocking {
            val body = fixture("krk-karlovac-zagreb").replace("110000", "-1")
            enqueue(200, body)

            assertEquals(RouteProviderError.InvalidResponse, provider().route(points).errorOrNull())
        }

    @Test
    fun `status and no route failures expose typed errors without provider details`() =
        runBlocking {
            val provider = provider()
            enqueue(401, TEST_TOKEN)
            enqueue(429, TEST_TOKEN, retryAfter = "15")
            enqueue(503, TEST_TOKEN, retryAfter = "0")
            enqueue(200, """{"code":"NoRoute"}""")
            enqueue(200, "malformed body")

            assertEquals(RouteProviderError.Unauthorized, provider.route(points).errorOrNull())
            assertEquals(RouteProviderError.RateLimited(Duration.ofSeconds(15)), provider.route(points).errorOrNull())
            assertEquals(RouteProviderError.Http(503), provider.route(points).errorOrNull())
            assertEquals(RouteProviderError.NoRoute, provider.route(points).errorOrNull())
            assertEquals(RouteProviderError.InvalidResponse, provider.route(points).errorOrNull())
            assertEquals(5, server.requestCount)
        }

    @Test
    fun `network timeout maps to a typed error`() =
        runBlocking {
            server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())

            val shortTimeout = http.newBuilder().callTimeout(Duration.ofMillis(500)).build()
            assertEquals(RouteProviderError.Timeout, provider(shortTimeout).route(points).errorOrNull())
        }

    @Test
    fun `invalid points are rejected before network IO`() =
        runBlocking {
            assertEquals(RouteProviderError.InvalidRequest, provider().route(List(26) { points[it % points.size] }).errorOrNull())
            assertEquals(RouteProviderError.InvalidRequest, provider().route(listOf(points.first(), points.first())).errorOrNull())
            assertEquals(0, server.requestCount)
        }

    private fun provider(client: OkHttpClient = http) =
        RouteProviders.select(
            TEST_TOKEN,
            Dispatchers.IO,
            readFixture = { error("Live routes must never read fixtures") },
            mapbox = { MapboxRouteProvider.create(it, Dispatchers.IO, Clock.systemUTC(), server.url("/"), client) },
            keyless = { error("A token must never select keyless routing") },
        )

    private fun enqueue(
        code: Int,
        body: String,
        retryAfter: String? = null,
    ) {
        val response = MockResponse.Builder().code(code).body(body)
        retryAfter?.let { response.addHeader("Retry-After", it) }
        server.enqueue(response.build())
    }

    private fun fixture(name: String): String =
        requireNotNull(javaClass.getResourceAsStream("/journey/$name.json")).bufferedReader().use { it.readText() }

    private companion object {
        const val TEST_TOKEN = "pk.synthetic-test"
    }
}
