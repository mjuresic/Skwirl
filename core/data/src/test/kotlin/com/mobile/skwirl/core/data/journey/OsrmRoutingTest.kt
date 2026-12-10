package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.domain.journey.RoadSpan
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.Clock
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.time.TimeSource

class OsrmRoutingTest {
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
    fun `request uses the OSRM path, lon lat order, a generic user agent and no key`() =
        runBlocking {
            enqueue(200, fixture("krk-karlovac-zagreb"))

            val result = requireNotNull(osrm().route(points).getOrNull())
            val request = requireNotNull(server.takeRequest(1, TimeUnit.SECONDS))

            assertEquals("/route/v1/driving/14.5753,45.0256;15.5553,45.4929;15.9819,45.815", request.url.encodedPath)
            assertEquals("geojson", request.url.queryParameter("geometries"))
            assertEquals("full", request.url.queryParameter("overview"))
            assertEquals("distance,duration", request.url.queryParameter("annotations"))
            assertEquals("true", request.url.queryParameter("steps"))
            assertEquals(null, request.url.queryParameter("access_token"))
            assertEquals(ROUTING_USER_AGENT, request.headers["User-Agent"])
            assertEquals(RouteSource.OSRM, result.source)
            assertNull("OSRM has no live traffic: unknown, never \"no incidents\"", result.incidents)
            assertEquals(listOf(2, 4), result.route.legEndIndices)
            assertEquals(204_000.0, result.route.totalMeters, 0.0)
        }

    @Test
    fun `repeated vertices with empty segments are merged instead of rejecting the route`() =
        runBlocking {
            enqueue(200, fixture("krk-karlovac-zagreb-repeated-vertex"))

            val route = requireNotNull(osrm().route(points).getOrNull()).route

            assertEquals(listOf(2, 4), route.legEndIndices)
            assertEquals(204_000.0, route.totalMeters, 0.0)
            assertEquals(8_900.0, route.totalDriveSeconds, 0.0)
        }

    @Test
    fun `steps name the roads along the route, scaled onto each leg and merged across a stop`() =
        runBlocking {
            enqueue(200, fixture("krk-karlovac-zagreb-steps"))

            val provided = requireNotNull(osrm().route(points).getOrNull())

            // Leg 2's steps add up to 53 km of its 54 km: they are stretched to fit the leg.
            val motorwayEnd = 150_000.0 + 50_000.0 * 54.0 / 53.0
            val expected =
                listOf(
                    RoadSpan(0.0, 20_000.0, "D102", "Krčki most"),
                    RoadSpan(22_000.0, motorwayEnd, "A6", "Autocesta Rijeka – Zagreb"),
                    RoadSpan(motorwayEnd, 204_000.0, null, "Ulica grada Vukovara"),
                )
            assertEquals(expected.map { it.ref to it.name }, provided.roads.map { it.ref to it.name })
            expected.zip(provided.roads).forEach { (want, got) ->
                assertEquals(want.startMeters, got.startMeters, 0.01)
                assertEquals(want.endMeters, got.endMeters, 0.01)
            }
            assertEquals("D102", provided.roadAt(5_000.0)?.label)
            assertEquals(null, provided.roadAt(21_000.0))
            assertEquals("A6", provided.roadAt(150_000.0)?.label)
            assertEquals("Ulica grada Vukovara", provided.roadAt(204_000.0)?.label)
        }

    @Test
    fun `steps with an invalid distance name no roads but keep the route`() =
        runBlocking {
            enqueue(200, fixture("krk-karlovac-zagreb-steps").replace("\"distance\": 20000", "\"distance\": -1"))

            val provided = requireNotNull(osrm().route(points).getOrNull())

            assertEquals(204_000.0, provided.route.totalMeters, 0.0)
            // Leg 1 is dropped; leg 2's roads remain.
            assertEquals(listOf("A6", "Ulica grada Vukovara"), provided.roads.map { it.label })
        }

    @Test
    fun `OSRM 400 codes and rate limits map to typed errors`() =
        runBlocking {
            val provider = osrm()
            enqueue(400, """{"code":"NoSegment","message":"Could not find a matching segment"}""")
            enqueue(400, """{"code":"InvalidQuery"}""")
            enqueue(400, "not json")
            enqueue(429, "", retryAfter = "15")

            assertEquals(RouteProviderError.NoRoute, provider.route(points).errorOrNull())
            assertEquals(RouteProviderError.InvalidRequest, provider.route(points).errorOrNull())
            assertEquals(RouteProviderError.Http(400), provider.route(points).errorOrNull())
            assertEquals(RouteProviderError.RateLimited(Duration.ofSeconds(15)), provider.route(points).errorOrNull())
        }

    @Test
    fun `requests are spaced by the minimum interval`() =
        runBlocking {
            val provider = osrm(minInterval = Duration.ofMillis(400))
            repeat(2) { enqueue(200, fixture("krk-karlovac-zagreb")) }

            provider.route(points)
            val start = TimeSource.Monotonic.markNow()
            provider.route(points)

            assertTrue(start.elapsedNow().inWholeMilliseconds >= 350)
        }

    @Test
    fun `offline falls back to a nearby preset but keeps typed errors elsewhere`() =
        runBlocking {
            val unreachable = server.url("/")
            server.close()
            val provider =
                RouteProviders.select(
                    "",
                    Dispatchers.IO,
                    // Gradle runs unit tests from the module directory.
                    readFixture = { name -> File("src/main/assets/journey/$name").readText() },
                    mapbox = { error("No token") },
                    keyless = { OsrmRouteProvider.create(Dispatchers.IO, Clock.systemUTC(), unreachable, http, Duration.ZERO) },
                )
            val nearKrk = Coordinates.of(45.03, 14.58)
            val pula = Coordinates.of(44.8666, 13.8496)

            assertEquals(RouteProviderError.Connection, provider.route(listOf(pula, DemoRoute.KRK_ZAGREB.points.last())).errorOrNull())
            val demo = requireNotNull(provider.route(listOf(nearKrk, DemoRoute.KRK_ZAGREB.points.last())).getOrNull())
            assertEquals(RouteSource.DEMO_FIXTURE, demo.source)
        }

    @Test
    fun `stalled server maps to timeout`() =
        runBlocking {
            server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())

            val shortTimeout = http.newBuilder().callTimeout(Duration.ofMillis(500)).build()
            assertEquals(RouteProviderError.Timeout, osrm(client = shortTimeout).route(points).errorOrNull())
        }

    private fun osrm(
        client: OkHttpClient = http,
        minInterval: Duration = Duration.ZERO,
    ) = OsrmRouteProvider.create(Dispatchers.IO, Clock.systemUTC(), server.url("/"), client, minInterval)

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
}
