package com.mobile.skwirl.core.data.weather.openmeteo

import android.util.Log
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.time.Duration

private const val LOG_TAG = "SkwirlHttp"
private const val NANOS_PER_MILLI = 1_000_000L
private const val CONNECT_TIMEOUT_SECONDS = 10L
private const val READ_TIMEOUT_SECONDS = 10L
private const val CALL_TIMEOUT_SECONDS = 20L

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
            // Never follow a redirect from https to http.
            .followSslRedirects(false)
            .apply { if (enableDebugLogging) addInterceptor(RedactedHttpLoggingInterceptor(log)) }
            .build()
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
