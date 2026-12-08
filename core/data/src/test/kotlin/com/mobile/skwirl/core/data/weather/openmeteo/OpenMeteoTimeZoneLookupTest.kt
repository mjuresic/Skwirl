package com.mobile.skwirl.core.data.weather.openmeteo

import com.mobile.skwirl.core.domain.place.Coordinates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class OpenMeteoTimeZoneLookupTest {
    private val server = MockWebServer()
    private val httpClient = OpenMeteoHttpClient.create()

    /** A public city centre (Denver), in a country with several zones. */
    private val denver = Coordinates.of(39.74, -104.99)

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

    private fun lookup(timeout: Duration = 5.seconds) =
        OpenMeteoTimeZoneLookup.create(server.url("/"), httpClient, Clock.systemUTC(), Dispatchers.IO, timeout)

    private fun enqueue(
        body: String,
        code: Int = 200,
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .body(body)
            .build(),
    )

    private fun zone() = runBlocking { lookup().zoneAt(denver) }

    @Test
    fun `asks for the zone of the coordinates and nothing else`() {
        // The shape of the live answer to a request without variables.
        enqueue("""{"latitude":39.746895,"longitude":-104.987076,"utc_offset_seconds":-25200,"timezone":"America/Denver"}""")

        assertEquals(ZoneId.of("America/Denver"), zone())
        val url = server.takeRequest().url
        assertEquals("/v1/forecast", url.encodedPath)
        assertEquals(setOf("latitude", "longitude", "timezone"), url.queryParameterNames)
        assertEquals("auto", url.queryParameter("timezone"))
    }

    @Test
    fun `an answer without a usable zone is no answer`() {
        listOf("""{"latitude":1.0}""", """{"timezone":"Nowhere/Nothing"}""", """{"timezone":7}""", "[]", "not json")
            .forEach { body ->
                enqueue(body)
                assertNull(body, zone())
            }
    }

    @Test
    fun `a refused request is no answer`() {
        enqueue("""{"error":true}""", code = 400)

        assertNull(zone())
    }

    @Test
    fun `a provider that does not answer is given up on`() {
        server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())

        assertNull(runBlocking { lookup(timeout = 200.milliseconds).zoneAt(denver) })
    }

    @Test
    fun `cancellation is not turned into no answer`() {
        server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())

        runBlocking {
            val result = async(Dispatchers.IO) { lookup().zoneAt(denver) }
            assertNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            result.cancelAndJoin()
            assertTrue(result.isCancelled)
        }
    }
}
