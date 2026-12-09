package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoForecastClient
import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoHttpClient
import com.mobile.skwirl.core.data.weather.openmeteo.fixture
import com.mobile.skwirl.core.data.weather.openmeteo.retrievedAt
import com.mobile.skwirl.core.data.weather.openmeteo.split
import com.mobile.skwirl.core.data.weather.openmeteo.zagreb
import com.mobile.skwirl.core.domain.journey.CheckpointError
import com.mobile.skwirl.core.domain.journey.CheckpointSampler
import com.mobile.skwirl.core.domain.journey.RoutePosition
import com.mobile.skwirl.core.domain.journey.TimedCheckpoint
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

class OpenMeteoRouteForecastRepositoryTest {
    private val server = MockWebServer()
    private val httpClient = OpenMeteoHttpClient.create()
    private val hour = retrievedAt.truncatedTo(ChronoUnit.HOURS)
    private var now = retrievedAt
    private val clock =
        object : Clock() {
            override fun instant() = now

            override fun getZone() = ZoneOffset.UTC

            override fun withZone(zone: ZoneId): Clock = Clock.fixed(instant(), zone)
        }

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
        httpClient.dispatcher.executorService.shutdown()
        httpClient.connectionPool.evictAll()
    }

    @Test
    fun `recorded locations follow request IDs and coarsened duplicates share one forecast`() {
        runBlocking {
            server.enqueue(recordedBatch())
            val repo = repository()
            val checkpoints =
                listOf(
                    checkpoint(zagreb.coordinates),
                    checkpoint(split.coordinates),
                    checkpoint(Coordinates.of(45.821, 15.981)),
                )
            val forecasts = checkNotNull(repo.load(checkpoints).getOrNull())
            assertEquals(
                listOf(-1.8, 8.6, -1.8),
                forecasts.map {
                    it
                        .sample(hour)
                        ?.weather
                        ?.temperature
                        ?.value
                },
            )

            val query = request().url
            assertEquals("45.82,43.51", query.queryParameter("latitude"))
            assertEquals("15.98,16.44", query.queryParameter("longitude"))
            assertEquals("GMT,GMT", query.queryParameter("timezone"))
            assertEquals("unixtime", query.queryParameter("timeformat"))
            assertEquals("3", query.queryParameter("forecast_days"))

            checkNotNull(forecasts.first().sample(hour.plusSeconds(3600)))
            repo.load(checkpoints.reversed())
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun `rate limited batch leaves successful checkpoints available`() {
        runBlocking {
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse =
                        if (request.url
                                .queryParameter("latitude")
                                ?.split(',')
                                ?.size == 2
                        ) {
                            recordedBatch()
                        } else {
                            MockResponse
                                .Builder()
                                .code(429)
                                .addHeader("Retry-After", "90")
                                .build()
                        }
                }
            val checkpoints =
                List(10) { checkpoint(Coordinates.of(it.toDouble(), 0.0)) } +
                    listOf(checkpoint(zagreb.coordinates), checkpoint(split.coordinates))
            val forecasts = checkNotNull(repository().load(checkpoints).getOrNull())
            assertEquals(2, server.requestCount)
            forecasts.take(10).forEach {
                val error = it.refreshError as WeatherError.RateLimited
                assertEquals(Duration.ofSeconds(90), error.retryAfter)
                assertNull(it.sample(hour))
            }
            assertEquals(
                listOf(-1.8, 8.6),
                forecasts.takeLast(2).map {
                    it
                        .sample(hour)
                        ?.weather
                        ?.temperature
                        ?.value
                },
            )
        }
    }

    @Test
    fun `retry after holds subsequent routes until the deadline`() {
        assertHold("90", Duration.ofSeconds(90))
    }

    @Test
    fun `short retry after is recorded by the client without retrying the batch`() {
        assertHold("5", Duration.ofSeconds(5))
    }

    @Test
    fun `rate limit without a header holds subsequent routes for one minute`() {
        assertHold(null, Duration.ofMinutes(1))
    }

    private fun assertHold(
        retryAfter: String?,
        wait: Duration,
    ) {
        runBlocking {
            val response = MockResponse.Builder().code(429)
            retryAfter?.let { response.addHeader("Retry-After", it) }
            server.enqueue(response.build())
            server.enqueue(MockResponse.Builder().code(400).build())
            val repo = repository()
            repo.load(listOf(checkpoint(zagreb.coordinates)))
            val afterFirstLoad = server.requestCount
            assertEquals(1, afterFirstLoad)
            val otherRoute = listOf(checkpoint(split.coordinates))
            now += wait.minusSeconds(1)
            val held = checkNotNull(repo.load(otherRoute).getOrNull()).single()
            assertEquals(Duration.ofSeconds(1), (held.refreshError as WeatherError.RateLimited).retryAfter)
            assertEquals(afterFirstLoad, server.requestCount)
            now += Duration.ofSeconds(1)
            repo.load(otherRoute)
            assertEquals(afterFirstLoad + 1, server.requestCount)
        }
    }

    @Test
    fun `provider horizon is capped and uncovered instants stay unknown`() {
        runBlocking {
            server.enqueue(MockResponse(body = fixture("forecast_zagreb.json")))
            val checkpoints = listOf(checkpoint(zagreb.coordinates, hour.plus(Duration.ofDays(20))))
            val forecast = checkNotNull(repository().load(checkpoints).getOrNull()).single()
            assertEquals("16", request().url.queryParameter("forecast_days"))
            assertNull(forecast.sample(checkpoints.single().arrival))
        }
    }

    @Test
    fun `longer trip with dwell expands the cached request window`() {
        runBlocking {
            repeat(2) { server.enqueue(MockResponse(body = fixture("forecast_zagreb.json"))) }
            val repository = repository()
            val start = checkpoint(zagreb.coordinates)
            repository.load(listOf(start))
            assertEquals("3", request().url.queryParameter("forecast_days"))

            val stop = checkpoint(zagreb.coordinates, hour.plus(Duration.ofHours(46)))
            repository.load(listOf(start, stop.copy(departure = stop.arrival.plus(Duration.ofHours(6)))))
            assertEquals("5", request().url.queryParameter("forecast_days"))
        }
    }

    @Test
    fun `checkpoint cap is enforced before deduplication`() {
        runBlocking {
            val checkpoints = List(CheckpointSampler.MAX_CHECKPOINTS + 1) { checkpoint(zagreb.coordinates) }
            assertEquals(CheckpointError.TooManyCheckpoints, repository().load(checkpoints).errorOrNull())
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun `expired cache can supply covered hours after a failed refresh`() {
        runBlocking {
            server.enqueue(MockResponse(body = fixture("forecast_zagreb.json")))
            server.enqueue(MockResponse.Builder().code(400).build())
            val repository = repository()
            val checkpoints = listOf(checkpoint(zagreb.coordinates))
            repository.load(checkpoints)
            now = now.plus(Duration.ofHours(1))
            val forecast = checkNotNull(repository.load(checkpoints).getOrNull()).single()
            assertEquals(retrievedAt, forecast.retrievedAt)
            assertEquals(now, forecast.expiresAt)
            assertTrue(forecast.refreshError is WeatherError.Http)
            assertNotNull(forecast.sample(hour))
            assertEquals(2, server.requestCount)
        }
    }

    @Test
    fun `unusable location is flagged without shifting the next response row`() {
        runBlocking {
            server.enqueue(MockResponse(body = fixture("synthetic_route_partial.json")))
            val checkpoints = listOf(checkpoint(zagreb.coordinates), checkpoint(split.coordinates))
            val forecasts = checkNotNull(repository().load(checkpoints).getOrNull())
            assertTrue(forecasts[0].refreshError is WeatherError.Parse)
            assertNull(forecasts[0].sample(hour))
            val sample = checkNotNull(forecasts[1].sample(hour))
            assertEquals(8.0, sample.weather.temperature?.value)
            assertNull(sample.weather.visibility)
        }
    }

    @Test
    fun `cancelled batch releases the next load without caching a failure`() {
        runBlocking {
            server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())
            server.enqueue(MockResponse(body = fixture("forecast_zagreb.json")))
            val repository = repository()
            val checkpoints = listOf(checkpoint(zagreb.coordinates))
            val pending = async { repository.load(checkpoints) }
            withContext(Dispatchers.IO) { request() }
            pending.cancelAndJoin()
            assertTrue(pending.isCancelled)
            assertNotNull(
                repository
                    .load(checkpoints)
                    .getOrNull()
                    ?.single()
                    ?.sample(hour),
            )
            assertEquals(2, server.requestCount)
        }
    }

    @Test
    fun `cancelling a wave preserves rate limit returned by one batch`() {
        runBlocking {
            val siblingStarted = CompletableDeferred<Unit>()
            var requests = 0
            val repository =
                OpenMeteoRouteForecastRepository(
                    fetchBatch = { points, _, onRateLimited ->
                        requests++
                        if (points.size == 10) {
                            val limit = WeatherError.RateLimited(Duration.ofSeconds(90))
                            onRateLimited(limit)
                            DomainResult.Failure(limit)
                        } else {
                            check(requests == 2) { "A replacement request bypassed the rate limit" }
                            siblingStarted.complete(Unit)
                            awaitCancellation()
                        }
                    },
                    clock = clock,
                    dispatcher = Dispatchers.Unconfined,
                )
            val route = List(11) { checkpoint(Coordinates.of(it.toDouble(), 0.0)) }
            val pending = async { repository.load(route) }
            siblingStarted.await()
            pending.cancelAndJoin()

            val replacement = checkNotNull(repository.load(listOf(checkpoint(split.coordinates))).getOrNull()).single()
            assertTrue(replacement.refreshError is WeatherError.RateLimited)
            assertEquals(2, requests)
        }
    }

    @Test
    fun `short HTTP retry after survives cancellation before dispatcher handoff`() {
        runBlocking {
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(429)
                    .addHeader("Retry-After", "5")
                    .build(),
            )
            val client = OpenMeteoForecastClient.create(server.url("/"), httpClient, clock, Dispatchers.IO)
            val repository =
                OpenMeteoRouteForecastRepository(
                    fetchBatch = { points, days, recordLimit ->
                        val batchJob = currentCoroutineContext().job
                        client.fetchHourlyBatch(points, days) { limit ->
                            recordLimit(limit)
                            batchJob.cancel()
                        }
                    },
                    clock = clock,
                    dispatcher = Dispatchers.Default,
                )
            val pending = async { repository.load(listOf(checkpoint(zagreb.coordinates))) }
            pending.join()
            assertTrue(pending.isCancelled)

            val replacement = checkNotNull(repository.load(listOf(checkpoint(split.coordinates))).getOrNull()).single()
            assertEquals(Duration.ofSeconds(5), (replacement.refreshError as WeatherError.RateLimited).retryAfter)
            assertEquals(1, server.requestCount)
        }
    }

    private fun repository() =
        OpenMeteoRouteForecastRepository(
            OpenMeteoForecastClient.create(server.url("/"), httpClient, clock, Dispatchers.IO),
            clock,
            Dispatchers.Default,
        )

    private fun request(): RecordedRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

    private fun recordedBatch(): MockResponse = MockResponse(body = fixture("forecast_zagreb_split.json"))

    private fun checkpoint(
        point: Coordinates,
        at: Instant = hour,
    ) = TimedCheckpoint(RoutePosition(point, 0.0, 0.0), at, at, ZoneOffset.UTC, false, null)
}
