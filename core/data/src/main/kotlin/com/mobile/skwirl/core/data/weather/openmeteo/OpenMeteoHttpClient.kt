package com.mobile.skwirl.core.data.weather.openmeteo

import android.util.Log
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import java.io.IOException
import java.time.Duration

private const val LOG_TAG = "SkwirlHttp"
private const val NANOS_PER_MILLI = 1_000_000L
private const val CONNECT_TIMEOUT_SECONDS = 10L
private const val READ_TIMEOUT_SECONDS = 10L
private const val CALL_TIMEOUT_SECONDS = 20L
private const val HTTP_UNAVAILABLE = 503
internal const val RETRY_AFTER = "Retry-After"

/**
 * The OkHttp client for Open-Meteo endpoints. Create one per process and share it.
 *
 * Do not reuse it for providers that put coordinates or queries in the URL **path** (for example Mapbox Directions):
 * the debug log includes the path.
 */
object OpenMeteoHttpClient {
    /** @param enableDebugLogging pass `true` from debug builds only. */
    fun create(enableDebugLogging: Boolean = false): OkHttpClient = create(enableDebugLogging) { Log.d(LOG_TAG, it) }

    internal fun create(
        enableDebugLogging: Boolean,
        log: (String) -> Unit,
    ): OkHttpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS))
            .readTimeout(Duration.ofSeconds(READ_TIMEOUT_SECONDS))
            .callTimeout(Duration.ofSeconds(CALL_TIMEOUT_SECONDS))
            // Never follow a redirect from https to http. (The forecast client follows none at all.)
            .followSslRedirects(false)
            .apply { if (enableDebugLogging) addInterceptor(RedactedHttpLoggingInterceptor(log)) }
            .build()
}

/**
 * A derived client (same pool and dispatcher) that puts each call on the wire at most once, so that [RetryPolicy] alone
 * bounds the traffic. Left to itself OkHttp 5.5.1 repeats a request inside one call after a connection failure or 408,
 * for redirects, authentication challenges and HTTP/2 421, and for a 503 with `Retry-After: 0`.
 */
internal fun OkHttpClient.sendingEachCallOnce(): OkHttpClient =
    newBuilder()
        // Connection failures after sending, and 408. Trying further IP addresses while connecting is unaffected.
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .followSslRedirects(false)
        .authenticator(Authenticator.NONE)
        // 421 follow-ups need a coalesced HTTP/2 connection. Open-Meteo negotiates HTTP/1.1 only.
        .protocols(listOf(Protocol.HTTP_1_1))
        .addNetworkInterceptor(UnavailableFollowUpBlocker)
        .build()

/**
 * No client setting stops the 503 follow-up, which is driven by the header alone, so a zero `Retry-After` is removed
 * (the caller then backs off). A value too large for an Int, which would make OkHttp's own parsing throw, is capped.
 */
private object UnavailableFollowUpBlocker : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        val seconds =
            response
                .header(RETRY_AFTER)
                ?.takeIf { value -> response.code == HTTP_UNAVAILABLE && value.all { it in '0'..'9' } }
        return when {
            seconds.isNullOrEmpty() -> response
            seconds.all { it == '0' } -> response.newBuilder().removeHeader(RETRY_AFTER).build()
            seconds.toIntOrNull() == null -> response.newBuilder().header(RETRY_AFTER, Int.MAX_VALUE.toString()).build()
            else -> response
        }
    }
}

/**
 * Logs method, path, status and duration only. Query strings (which carry coordinates), headers, bodies and exception
 * messages (which can quote URLs) are never logged.
 */
internal class RedactedHttpLoggingInterceptor(
    private val log: (String) -> Unit,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val label = "${request.method} ${request.url.encodedPath}"
        val startedAt = System.nanoTime()

        fun elapsed() = "(${(System.nanoTime() - startedAt) / NANOS_PER_MILLI} ms)"
        try {
            val response = chain.proceed(request)
            log("$label -> ${response.code} ${elapsed()}")
            return response
        } catch (failure: IOException) {
            log("$label failed: ${failure.javaClass.simpleName} ${elapsed()}")
            throw failure
        }
    }
}
