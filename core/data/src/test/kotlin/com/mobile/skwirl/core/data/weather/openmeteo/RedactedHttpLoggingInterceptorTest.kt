package com.mobile.skwirl.core.data.weather.openmeteo

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RedactedHttpLoggingInterceptorTest {
    private val lines = mutableListOf<String>()

    private fun client(enabled: Boolean) =
        OpenMeteoHttpClient
            .create(enableDebugLogging = enabled, log = { lines += it })
            .newBuilder()
            .retryOnConnectionFailure(false)
            .build()

    private fun get(
        client: OkHttpClient,
        url: String,
    ): Int {
        val request =
            Request
                .Builder()
                .url(url)
                .header("X-Secret", "header-secret")
                .build()
        return client.newCall(request).execute().use { it.code }
    }

    @Test
    fun `logs method, path, status and duration only`() {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .body("""{"latitude":45.815}""")
                    .build(),
            )

            get(client(enabled = true), "${server.url("/v1/forecast")}?latitude=45.815&longitude=15.982")
        }

        val line = lines.single()
        assertTrue(line, Regex("""GET /v1/forecast -> 200 \(\d+ ms\)""").matches(line))
    }

    @Test
    fun `failures are logged by exception type without the url`() {
        val server = MockWebServer()
        server.start()
        val url = "${server.url("/v1/forecast")}?latitude=45.815&longitude=15.982"
        server.close()

        val thrown = runCatching { get(client(enabled = true), url) }.exceptionOrNull()

        assertTrue(thrown is IOException)
        val line = lines.single()
        assertTrue(line, Regex("""GET /v1/forecast failed: \w+ \(\d+ ms\)""").matches(line))
    }

    @Test
    fun `nothing is logged unless debug logging is enabled`() {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse.Builder().code(200).build())

            get(client(enabled = false), server.url("/v1/forecast").toString())
        }

        assertEquals(emptyList<String>(), lines)
    }
}
