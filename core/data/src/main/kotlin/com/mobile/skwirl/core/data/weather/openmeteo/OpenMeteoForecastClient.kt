package com.mobile.skwirl.core.data.weather.openmeteo

import com.mobile.skwirl.core.data.weather.ForecastRemoteDataSource
import com.mobile.skwirl.core.data.weather.RemoteForecast
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.result.map
import com.mobile.skwirl.core.domain.weather.FreshnessPolicy
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.time.Clock
import java.time.Duration

/**
 * Open-Meteo forecast API client (ADR-0009). Create it with [create].
 *
 * Failures and retries are handled by [OpenMeteoCallExecutor]; unusable bodies are `Parse`. With the production
 * configuration one fetch sends at most three requests: OkHttp's own follow-ups are disabled on the
 * derived client. An injected application interceptor is kept by `newBuilder()` and must not call `proceed()` more than
 * once, or it breaks this budget.
 * Error details never contain URLs, coordinates or provider messages.
 */
class OpenMeteoForecastClient private constructor(
    private val api: OpenMeteoApi,
    private val parser: OpenMeteoForecastParser,
    private val clock: Clock,
    private val ioDispatcher: CoroutineDispatcher,
    private val executor: OpenMeteoCallExecutor,
) : ForecastRemoteDataSource {
    override suspend fun fetchForecast(place: Place): DomainResult<RemoteForecast, WeatherError> =
        withContext(ioDispatcher) {
            executor.execute(
                request = {
                    api.forecast(
                        latitude = OpenMeteoRequest.coordinate(place.coordinates.latitude),
                        longitude = OpenMeteoRequest.coordinate(place.coordinates.longitude),
                        timezone = OpenMeteoRequest.timezone(place.timeZone),
                        fields = OpenMeteoRequest.fields,
                    )
                },
                parse = { body -> parser.parse(body, listOf(place), clock.instant()).map { it.single() } },
            )
        }

    internal suspend fun fetchHourlyBatch(
        points: List<Coordinates>,
        forecastDays: Int,
        onRateLimited: (WeatherError.RateLimited) -> Unit,
    ): DomainResult<List<HourlyLocationResult>, WeatherError> =
        withContext(ioDispatcher) {
            executor.execute(
                request = {
                    api.forecast(
                        latitude = points.joinToString(",") { OpenMeteoRequest.coordinate(it.latitude) },
                        longitude = points.joinToString(",") { OpenMeteoRequest.coordinate(it.longitude) },
                        timezone = points.joinToString(",") { "GMT" },
                        fields = OpenMeteoRequest.routeFields(forecastDays),
                    )
                },
                parse = { body -> parser.parseHourly(body, points.size) },
                onRateLimited = onRateLimited,
            )
        }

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
                executor = OpenMeteoCallExecutor(clock, pause),
            )
    }
}
