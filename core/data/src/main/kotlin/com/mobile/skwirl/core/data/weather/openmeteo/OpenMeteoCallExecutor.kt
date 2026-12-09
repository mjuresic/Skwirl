package com.mobile.skwirl.core.data.weather.openmeteo

import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.UnknownHostException
import java.time.Clock
import java.time.Duration
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

private const val HTTP_TOO_MANY_REQUESTS = 429
private const val FIRST_SERVER_ERROR = 500
private const val LAST_SERVER_ERROR = 599

/**
 * Runs one Open-Meteo operation with bounded retries and maps its failures (ADR-0009): transport problems to `Network`,
 * 429 to `RateLimited` and other non-2xx statuses to `Http`. Only transport failures, 5xx and 429 with a short
 * Retry-After are retried. Error details never contain URLs, request values or provider messages.
 *
 * The request budget holds only if the Retrofit service behind `request` uses a [sendingEachCallOnce] client.
 */
internal class OpenMeteoCallExecutor(
    private val clock: Clock,
    private val pause: suspend (Duration) -> Unit,
    private val retryPolicy: RetryPolicy = RetryPolicy(),
) {
    /**
     * @param parse turns the body of a successful response into the result; it is never retried.
     * @param onRateLimited observes a 429 synchronously before any retry or dispatcher handoff.
     * When supplied, the caller owns the rate limit and this operation does not retry the 429.
     */
    suspend fun <T> execute(
        request: suspend () -> Response<ResponseBody>,
        parse: (String) -> DomainResult<T, WeatherError>,
        onRateLimited: ((WeatherError.RateLimited) -> Unit)? = null,
    ): DomainResult<T, WeatherError> {
        var retries = 0
        var attempt = attempt(request, parse, onRateLimited)
        while (attempt.isTransient) {
            val wait = retryPolicy.delayBeforeRetry(retries, attempt.retryAfter) ?: break
            pause(wait)
            retries++
            attempt = attempt(request, parse, onRateLimited)
        }
        return attempt.result
    }

    private suspend fun <T> attempt(
        request: suspend () -> Response<ResponseBody>,
        parse: (String) -> DomainResult<T, WeatherError>,
        onRateLimited: ((WeatherError.RateLimited) -> Unit)?,
    ): Attempt<T> =
        try {
            val response = request()
            if (response.isSuccessful) {
                Attempt(parse(response.body()?.string().orEmpty()))
            } else {
                httpFailure(
                    response.code(),
                    parseRetryAfter(response.headers()[RETRY_AFTER], clock.instant()),
                    onRateLimited,
                )
            }
        } catch (failure: IOException) {
            // A cancelled call can surface as an IOException; report cancellation as cancellation.
            currentCoroutineContext().ensureActive()
            networkFailure(failure)
        }

    private fun <T> httpFailure(
        status: Int,
        retryAfter: Duration?,
        onRateLimited: ((WeatherError.RateLimited) -> Unit)?,
    ): Attempt<T> {
        val detail = "HTTP $status"
        return if (status == HTTP_TOO_MANY_REQUESTS) {
            val error = WeatherError.RateLimited(retryAfter, detail)
            onRateLimited?.invoke(error)
            Attempt(
                result = DomainResult.Failure(error),
                isTransient = onRateLimited == null && retryAfter != null,
                retryAfter = retryAfter,
            )
        } else {
            Attempt(
                result = DomainResult.Failure(WeatherError.Http(status, detail)),
                isTransient = status in FIRST_SERVER_ERROR..LAST_SERVER_ERROR,
                retryAfter = retryAfter,
            )
        }
    }

    private fun <T> networkFailure(failure: IOException): Attempt<T> {
        val kind =
            when (failure) {
                is UnknownHostException -> NetworkFailureKind.OFFLINE
                is InterruptedIOException -> NetworkFailureKind.TIMEOUT
                else -> NetworkFailureKind.CONNECTION
            }
        return Attempt(
            result = DomainResult.Failure(WeatherError.Network(kind, failure.javaClass.simpleName)),
            // A rejected certificate will be rejected again.
            isTransient = failure !is SSLHandshakeException && failure !is SSLPeerUnverifiedException,
        )
    }

    private class Attempt<T>(
        val result: DomainResult<T, WeatherError>,
        val isTransient: Boolean = false,
        val retryAfter: Duration? = null,
    )
}
