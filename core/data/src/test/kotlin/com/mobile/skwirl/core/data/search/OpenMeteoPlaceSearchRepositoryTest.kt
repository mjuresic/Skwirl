package com.mobile.skwirl.core.data.search

import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoHttpClient
import com.mobile.skwirl.core.data.weather.openmeteo.fixture
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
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
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

private const val NO_MATCH = """{"generationtime_ms":0.05}"""

class OpenMeteoPlaceSearchRepositoryTest {
    private val server = MockWebServer()
    private val pauses = mutableListOf<Duration>()
    private val logLines = mutableListOf<String>()
    private val httpClient = OpenMeteoHttpClient.create(enableDebugLogging = true, log = { logLines += it })
    private val clock = Clock.fixed(Instant.parse("2026-12-08T00:00:00Z"), ZoneOffset.UTC)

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

    private fun repository() =
        OpenMeteoPlaceSearchRepository.create(
            baseUrl = server.url("/"),
            httpClient = httpClient,
            clock = clock,
            ioDispatcher = Dispatchers.IO,
            pause = { pauses += it },
        )

    private fun search(
        query: String = "Split",
        limit: Int = 10,
        language: String? = null,
    ): DomainResult<List<Place>, WeatherError> = runBlocking { repository().search(query, limit, language) }

    private fun enqueue(
        code: Int = 200,
        body: String = NO_MATCH,
        retryAfter: String? = null,
    ) {
        val response = MockResponse.Builder().code(code).body(body)
        retryAfter?.let { response.addHeader("Retry-After", it) }
        server.enqueue(response.build())
    }

    private fun takeUrl(): HttpUrl = server.takeRequest().url

    @Test
    fun `public factory calls the https geocoding endpoint`() {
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
                        .body(NO_MATCH.toResponseBody())
                        .build()
                }.build()
        val repository = OpenMeteoPlaceSearchRepository.create(clock, Dispatchers.IO, noNetwork)

        runBlocking { repository.search("Split") }

        assertEquals("https://geocoding-api.open-meteo.com/v1/search?name=Split&count=10&format=json", "$requested")
    }

    @Test
    fun `exact name matches come first and the provider order is otherwise kept`() {
        val body =
            """{"results":[
            {"id":1,"name":"Nias Island","latitude":1.1,"longitude":97.5,"country":"Indonesia","timezone":"Asia/Jakarta"},
            {"id":2,"name":"Batam","latitude":1.1,"longitude":104.0,"country":"Indonesia","timezone":"Asia/Jakarta"},
            {"id":3,"name":"Pula","latitude":44.87,"longitude":13.85,"country":"Croatia","timezone":"Europe/Zagreb"},
            {"id":4,"name":"Pula","latitude":39.0,"longitude":9.0,"country":"Italy","timezone":"Europe/Rome"}]}"""
        enqueue(body = body)

        val names = requireNotNull(search("pula").getOrNull()).map { "${it.name}, ${it.country}" }

        assertEquals(listOf("Pula, Croatia", "Pula, Italy", "Nias Island, Indonesia", "Batam, Indonesia"), names)
    }

    @Test
    fun `success returns the mapped places`() {
        enqueue(body = fixture("geocoding_split.json"))

        val places = requireNotNull(search().getOrNull())

        assertEquals(10, places.size)
        assertEquals("Split", places.first().name)
        assertEquals("/v1/search", takeUrl().encodedPath)
    }

    @Test
    fun `no match is an empty success`() {
        enqueue()

        assertEquals(DomainResult.Success(emptyList<Place>()), search("qqzzxx"))
    }

    @Test
    fun `Unicode names are percent-encoded as UTF-8`() {
        val encoded =
            mapOf(
                "Čakovec" to "%C4%8Cakovec",
                "Šibenik" to "%C5%A0ibenik",
                "Kraljevica" to "Kraljevica",
                "Zürich" to "Z%C3%BCrich",
                // Decomposed input (u + combining diaeresis) is sent composed.
                "Zu\u0308rich" to "Z%C3%BCrich",
                "A&B + C#" to "A%26B%20%2B%20C%23",
            )

        for ((query, expected) in encoded) {
            enqueue()
            search(query)
            assertEquals(query, "name=$expected&count=10&format=json", takeUrl().encodedQuery)
        }
    }

    @Test
    fun `query is trimmed and a blank one is not sent`() {
        enqueue()

        search("  Split \n")
        val blank = search("   ")

        assertEquals("Split", takeUrl().queryParameter("name"))
        assertEquals(DomainResult.Success(emptyList<Place>()), blank)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `count is bounded and language is passed through only when given`() {
        repeat(3) { enqueue() }

        search(limit = 500, language = "hr")
        search(limit = 0, language = " ")
        search(limit = 25)

        val first = takeUrl()
        assertEquals("100", first.queryParameter("count"))
        assertEquals("hr", first.queryParameter("language"))
        val second = takeUrl()
        assertEquals("1", second.queryParameter("count"))
        assertFalse("language" in second.queryParameterNames)
        assertEquals("25", takeUrl().queryParameter("count"))
    }

    @Test
    fun `server errors are retried within three requests`() {
        repeat(4) { enqueue(500) }

        assertEquals(WeatherError.Http(500, "HTTP 500"), search().errorOrNull())
        assertEquals(3, server.requestCount)
        assertEquals(listOf(Duration.ofMillis(500), Duration.ofSeconds(1)), pauses)
    }

    @Test
    fun `OkHttp does not add follow-ups to the request budget`() {
        repeat(8) { enqueue(503, retryAfter = "0") }

        assertEquals(WeatherError.Http(503, "HTTP 503"), search().errorOrNull())
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `rate limit is reported, and retried only with a short Retry-After`() {
        enqueue(429)
        enqueue(429, retryAfter = "2")
        enqueue()

        assertEquals(WeatherError.RateLimited(null, "HTTP 429"), search().errorOrNull())
        assertTrue(search().isSuccess)
        assertEquals(listOf(Duration.ofSeconds(2)), pauses)
    }

    @Test
    fun `dropped connection is a connection error`() {
        repeat(3) { server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()) }

        val error = search().errorOrNull()

        assertEquals(NetworkFailureKind.CONNECTION, (error as WeatherError.Network).kind)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `malformed json is a parse error and is not retried`() {
        enqueue(body = """{"results":[""")

        assertEquals(WeatherError.Parse("malformed search response"), search().errorOrNull())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `cancelling an in-flight search propagates cancellation`() {
        server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())
        var returned = false

        runBlocking {
            val call = async(Dispatchers.Default) { repository().search("Split").also { returned = true } }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS)) { "request never reached the server" }
            withTimeout(5_000) { call.cancelAndJoin() }

            val thrown = runCatching { call.await() }.exceptionOrNull()
            assertTrue("was $thrown", thrown is CancellationException)
        }
        assertFalse(returned)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `the query appears in no log line or error`() {
        val query = "Čakovec Secretstreet"
        enqueue()
        enqueue(400, """{"error":true,"reason":"bad name $query"}""")
        enqueue(200, """{"results": "$query"""")
        repeat(3) { server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()) }

        val results = List(4) { search(query) }

        assertEquals(6, logLines.size)
        val visible = (logLines + results.mapNotNull { it.errorOrNull()?.toString() }).joinToString("\n")
        for (fragment in listOf("akovec", "Secretstreet", "name=", "?")) {
            assertFalse("$fragment in $visible", visible.contains(fragment, ignoreCase = true))
        }
    }
}
