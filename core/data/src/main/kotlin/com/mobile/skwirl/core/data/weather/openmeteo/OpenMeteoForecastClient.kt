package com.mobile.skwirl.core.data.weather.openmeteo

import com.mobile.skwirl.core.data.weather.ForecastRemoteDataSource
import com.mobile.skwirl.core.data.weather.RemoteForecast
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.result.map
import com.mobile.skwirl.core.domain.weather.FreshnessPolicy
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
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
 * Open-Meteo forecast API client (ADR-0009). Create it with [create].
 *
 * Failures map to [WeatherError]: transport problems to `Network`, 429 to `RateLimited`, other non-2xx statuses to
 * `Http` and unusable bodies to `Parse`. Only transport failures, 5xx and 429 with a short Retry-After are retried, and
 * with the production configuration one fetch sends at most three requests: OkHttp's own follow-ups are disabled on the
 * derived client. An injected application interceptor is kept by `newBuilder()` and must not call `proceed()` more than
 * once, or it breaks this budget.
 * Error details never contain URLs, coordinates or provider messages.
 */
class OpenMeteoForecastClient private constructor(
    private val api: OpenMeteoApi,
    private val parser: OpenMeteoForecastParser,
    private val clock: Clock,
    private val ioDispatcher: CoroutineDispatcher,
    private val retryPolicy: RetryPolicy,
    private val pause: suspend (Duration) -> Unit,
) : ForecastRemoteDataSource {
    override suspend fun fetchForecast(place: Place): DomainResult<RemoteForecast, WeatherError> =
        withContext(ioDispatcher) {
            var retries = 0
            var attempt = attempt(place)
            while (attempt.isTransient) {
                val wait = retryPolicy.delayBeforeRetry(retries, attempt.retryAfter) ?: break
                pause(wait)
                retries++
                attempt = attempt(place)
            }
            attempt.result
        }

    private suspend fun attempt(place: Place): Attempt =
        try {
            val response =
                api.forecast(
                    latitude = OpenMeteoRequest.coordinate(place.coordinates.latitude),
                    longitude = OpenMeteoRequest.coordinate(place.coordinates.longitude),
                    timezone = OpenMeteoRequest.timezone(place.timeZone),
                    fields = OpenMeteoRequest.fields,
                )
            if (response.isSuccessful) {
                parsed(response.body()?.string().orEmpty(), place)
            } else {
                httpFailure(response.code(), parseRetryAfter(response.headers()[RETRY_AFTER], clock.instant()))
            }
        } catch (failure: IOException) {
            // A cancelled call can surface as an IOException; report cancellation as cancellation.
            currentCoroutineContext().ensureActive()
            networkFailure(failure)
        }

    private fun parsed(
        body: String,
        place: Place,
    ): Attempt = Attempt(parser.parse(body, listOf(place), clock.instant()).map { it.single() })

    private fun httpFailure(
        status: Int,
        retryAfter: Duration?,
    ): Attempt {
        val detail = "HTTP $status"
        return if (status == HTTP_TOO_MANY_REQUESTS) {
            // Without a Retry-After an immediate retry would only spend more of the quota.
            Attempt(
                result = DomainResult.Failure(WeatherError.RateLimited(retryAfter, detail)),
                isTransient = retryAfter != null,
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

    private fun networkFailure(failure: IOException): Attempt {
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

    private class Attempt(
        val result: DomainResult<RemoteForecast, WeatherError>,
        val isTransient: Boolean = false,
        val retryAfter: Duration? = null,
    )

    companion object {
        private const val BASE_URL = "https://api.open-meteo.com/"

        /**
         * @param clock stamps `retrievedAt` on forecasts.
         * @param ioDispatcher runs requests, parsing and retry waits.
         * @param httpClient defaults to [OpenMeteoHttpClient.create] without logging.
         */
        fun create(
            clock: Clock,
            ioDispatcher: CoroutineDispatcher,
            httpClient: OkHttpClient = OpenMeteoHttpClient.create(),
            freshnessPolicy: FreshnessPolicy = FreshnessPolicy.Default,
        ): OpenMeteoForecastClient =
            create(
                baseUrl = BASE_URL.toHttpUrl(),
                httpClient = httpClient,
                clock = clock,
                ioDispatcher = ioDispatcher,
                freshnessPolicy = freshnessPolicy,
            )

        internal fun create(
            baseUrl: HttpUrl,
            httpClient: OkHttpClient,
            clock: Clock,
            ioDispatcher: CoroutineDispatcher,
            freshnessPolicy: FreshnessPolicy = FreshnessPolicy.Default,
            pause: suspend (Duration) -> Unit = { delay(it.toMillis()) },
        ): OpenMeteoForecastClient =
            OpenMeteoForecastClient(
                api =
                    Retrofit
                        .Builder()
                        .baseUrl(baseUrl)
                        .client(httpClient.sendingEachCallOnce())
                        .build()
                        .create(OpenMeteoApi::class.java),
                parser = OpenMeteoForecastParser(OpenMeteoForecastMapper(freshnessPolicy)),
                clock = clock,
                ioDispatcher = ioDispatcher,
                retryPolicy = RetryPolicy(),
                pause = pause,
            )
    }
}
