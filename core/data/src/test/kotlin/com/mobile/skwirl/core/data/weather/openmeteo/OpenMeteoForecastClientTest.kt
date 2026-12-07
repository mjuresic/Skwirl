package com.mobile.skwirl.core.data.weather.openmeteo

import com.mobile.skwirl.core.data.weather.RemoteForecast
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.Clock
import java.time.Duration
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

class OpenMeteoForecastClientTest {
    private val server = MockWebServer()
    private val pauses = mutableListOf<Duration>()
    private val httpClient = OpenMeteoHttpClient.create()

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

    private fun client(
        http: OkHttpClient = httpClient,
        baseUrl: HttpUrl = server.url("/"),
        pause: suspend (Duration) -> Unit = { pauses += it },
    ) = OpenMeteoForecastClient.create(
        baseUrl = baseUrl,
        httpClient = http,
        clock = Clock.fixed(retrievedAt, ZoneOffset.UTC),
        ioDispatcher = Dispatchers.IO,
        pause = pause,
    )

    private fun fetch(
        place: Place = zagreb,
        client: OpenMeteoForecastClient = client(),
    ): DomainResult<RemoteForecast, WeatherError> = runBlocking { client.fetchForecast(place) }

    private fun enqueue(
        code: Int,
        body: String = "",
        retryAfter: String? = null,
    ) {
        val response = MockResponse.Builder().code(code).body(body)
        retryAfter?.let { response.addHeader("Retry-After", it) }
        server.enqueue(response.build())
    }

    private fun enqueueSuccess() = enqueue(200, fixture("forecast_zagreb.json"))

    private fun enqueueStall() = server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())

    @Test
    fun `public factory calls the https Open-Meteo endpoint`() {
        var requested: HttpUrl? = null
        val noNetwork =
            OkHttpClient
                .Builder()
                .addInterceptor { chain ->
                    requested = chain.request().url
                    Response
                        .Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(fixture("forecast_zagreb.json").toResponseBody())
                        .build()
                }.build()
        val client = OpenMeteoForecastClient.create(Clock.fixed(retrievedAt, ZoneOffset.UTC), Dispatchers.IO, noNetwork)

        assertTrue(fetch(client = client).isSuccess)

        assertEquals("https", requested?.scheme)
        assertEquals("api.open-meteo.com", requested?.host)
        assertEquals("/v1/forecast", requested?.encodedPath)
    }

    @Test
    fun `success returns the mapped forecast stamped with the injected clock`() {
        enqueueSuccess()

        val forecast = requireNotNull(fetch().getOrNull()).forecast

        assertEquals(retrievedAt, forecast.retrievedAt)
        assertEquals(zagreb, forecast.place)
        assertEquals(192, forecast.hourly.size)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `request asks for explicit fields, units, unix time and the place zone`() {
        enqueueSuccess()

        fetch()

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/v1/forecast", request.url.encodedPath)
        val query = request.url.queryParameterNames.associateWith { request.url.queryParameter(it) }
        assertEquals(
            mapOf(
                "latitude" to "45.815",
                "longitude" to "15.982",
                "timezone" to "Europe/Zagreb",
                "current" to
                    "temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,weather_code," +
                    "wind_speed_10m,wind_gusts_10m",
                "hourly" to
                    "temperature_2m,apparent_temperature,relative_humidity_2m,precipitation_probability," +
                    "precipitation,rain,snowfall,visibility,wind_speed_10m,wind_gusts_10m,weather_code",
                "daily" to
                    "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset",
                "temperature_unit" to "celsius",
                "wind_speed_unit" to "kmh",
                "precipitation_unit" to "mm",
                "timeformat" to "unixtime",
                "forecast_days" to "8",
            ),
            query,
        )
    }

    @Test
    fun `coordinates are sent as plain decimals and fixed offsets are not sent as zone names`() {
        enqueueSuccess()
        enqueueSuccess()
        val nearZero = Coordinates.of(latitude = 0.00001, longitude = -0.00002)

        fetch(Place("A", ZoneId.of("Z"), nearZero))
        fetch(Place("B", ZoneOffset.ofHours(2), nearZero))

        val first = server.takeRequest().url
        assertEquals("0.000010", first.queryParameter("latitude"))
        assertEquals("-0.000020", first.queryParameter("longitude"))
        assertEquals("GMT", first.queryParameter("timezone"))
        assertEquals("auto", server.takeRequest().url.queryParameter("timezone"))
    }

    @Test
    fun `server errors are retried at most twice with exponential backoff`() {
        repeat(4) { enqueue(500) }

        val error = fetch().errorOrNull()

        assertEquals(WeatherError.Http(500, "HTTP 500"), error)
        assertEquals(3, server.requestCount)
        assertEquals(listOf(Duration.ofMillis(500), Duration.ofSeconds(1)), pauses)
    }

    @Test
    fun `a transient server error recovers on retry`() {
        enqueue(502)
        enqueueSuccess()

        assertTrue(fetch().isSuccess)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `client errors are not retried and never echo the provider reason`() {
        enqueue(400, """{"error":true,"reason":"Latitude must be in range. Given: 45.815."}""")

        val error = fetch().errorOrNull()

        assertEquals(WeatherError.Http(400, "HTTP 400"), error)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `rate limit within the cap waits for Retry-After and retries`() {
        enqueue(429, retryAfter = "3")
        enqueueSuccess()

        assertTrue(fetch().isSuccess)
        assertEquals(listOf(Duration.ofSeconds(3)), pauses)
    }

    @Test
    fun `persistent rate limit is reported with Retry-After after bounded retries`() {
        repeat(4) { enqueue(429, retryAfter = "2") }

        val error = fetch().errorOrNull()

        assertEquals(WeatherError.RateLimited(Duration.ofSeconds(2), "HTTP 429"), error)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `rate limit beyond the cap or without Retry-After is returned immediately`() {
        enqueue(429, retryAfter = "3600")
        enqueue(429)

        assertEquals(WeatherError.RateLimited(Duration.ofHours(1), "HTTP 429"), fetch().errorOrNull())
        assertEquals(WeatherError.RateLimited(null, "HTTP 429"), fetch().errorOrNull())
        assertEquals(2, server.requestCount)
        assertTrue(pauses.isEmpty())
    }

    @Test
    fun `Retry-After given as an HTTP date is measured against the clock`() {
        enqueue(429, retryAfter = "Mon, 07 Dec 2026 21:38:18 GMT")

        assertEquals(WeatherError.RateLimited(Duration.ofHours(1), "HTTP 429"), fetch().errorOrNull())
    }

    @Test
    fun `unreadable Retry-After is ignored`() {
        enqueue(429, retryAfter = "soon")
        enqueue(429, retryAfter = "-4")

        assertEquals(WeatherError.RateLimited(null, "HTTP 429"), fetch().errorOrNull())
        assertEquals(WeatherError.RateLimited(null, "HTTP 429"), fetch().errorOrNull())
    }

    @Test
    fun `read and call timeouts are retried network timeouts`() {
        for (timeout in listOf(SocketTimeoutException(), InterruptedIOException("timeout"))) {
            var attempts = 0
            val timingOut =
                httpClient
                    .newBuilder()
                    .addInterceptor {
                        attempts++
                        throw timeout
                    }.build()

            val error = fetch(client = client(http = timingOut)).errorOrNull()

            assertEquals(WeatherError.Network(NetworkFailureKind.TIMEOUT, timeout.javaClass.simpleName), error)
            assertEquals(3, attempts)
        }
    }

    @Test
    fun `dns failure is reported as offline`() {
        val offline =
            httpClient
                .newBuilder()
                .dns { throw UnknownHostException("forecast.invalid") }
                .build()
        val unresolvable =
            server
                .url("/")
                .newBuilder()
                .host("forecast.invalid")
                .build()

        val error = fetch(client = client(http = offline, baseUrl = unresolvable)).errorOrNull()

        assertEquals(WeatherError.Network(NetworkFailureKind.OFFLINE, "UnknownHostException"), error)
        assertEquals(2, pauses.size)
    }

    @Test
    fun `dropped connection is a connection error within the request budget`() {
        repeat(6) { server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()) }

        val error = fetch().errorOrNull()

        assertEquals(NetworkFailureKind.CONNECTION, (error as WeatherError.Network).kind)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `persistent 503 asking for an immediate retry stays within three requests`() {
        repeat(8) { enqueue(503, retryAfter = "0") }

        val error = fetch().errorOrNull()

        assertEquals(WeatherError.Http(503, "HTTP 503"), error)
        assertEquals(3, server.requestCount)
        assertEquals(listOf(Duration.ofMillis(500), Duration.ofSeconds(1)), pauses)
    }

    @Test
    fun `503 with an enormous Retry-After gives up without crashing`() {
        repeat(3) { enqueue(503, retryAfter = "99999999999") }

        assertEquals(WeatherError.Http(503, "HTTP 503"), fetch().errorOrNull())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `request timeout status and redirects are not repeated behind the retry budget`() {
        repeat(2) { enqueue(408) }

        assertEquals(WeatherError.Http(408, "HTTP 408"), fetch().errorOrNull())
        assertEquals(1, server.requestCount)

        server.close()
        MockWebServer().use { redirecting ->
            redirecting.start()
            repeat(3) {
                redirecting.enqueue(
                    MockResponse
                        .Builder()
                        .code(302)
                        .addHeader("Location", "/v1/forecast")
                        .build(),
                )
            }

            val error = fetch(client = client(baseUrl = redirecting.url("/"))).errorOrNull()

            assertEquals(WeatherError.Http(302, "HTTP 302"), error)
            assertEquals(1, redirecting.requestCount)
        }
    }

    @Test
    fun `a response with timestamps only is a parse error`() {
        enqueue(200, """{"current":{"time":1800000000}}""")

        assertTrue(fetch().errorOrNull() is WeatherError.Parse)
    }

    @Test
    fun `malformed json is a parse error and is not retried`() {
        enqueue(200, """{"current":""")

        val error = fetch().errorOrNull()

        assertTrue(error is WeatherError.Parse)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `cancelling an in-flight request propagates cancellation`() {
        enqueueStall()
        var returned = false

        runBlocking {
            val call =
                async(Dispatchers.Default) {
                    client().fetchForecast(zagreb).also { returned = true }
                }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS)) { "request never reached the server" }
            withTimeout(5_000) { call.cancelAndJoin() }

            val thrown = runCatching { call.await() }.exceptionOrNull()
            assertTrue("was $thrown", thrown is CancellationException)
        }
        assertFalse(returned)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `cancelling during backoff stops retrying`() {
        repeat(3) { enqueue(500) }
        val pausing = CompletableDeferred<Unit>()
        val client =
            client(
                pause = {
                    pausing.complete(Unit)
                    awaitCancellation()
                },
            )

        runBlocking {
            val call = async(Dispatchers.Default) { client.fetchForecast(zagreb) }
            withTimeout(5_000) {
                pausing.await()
                call.cancelAndJoin()
            }
            assertTrue(call.isCancelled)
        }
        assertEquals(1, server.requestCount)
    }
}
