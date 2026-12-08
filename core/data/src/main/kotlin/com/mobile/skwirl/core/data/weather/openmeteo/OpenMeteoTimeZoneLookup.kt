package com.mobile.skwirl.core.data.weather.openmeteo

import com.mobile.skwirl.core.domain.location.TimeZoneLookup
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.time.Clock
import java.time.DateTimeException
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

/** The place is not shown before its zone is known, so this does not wait long before falling back. */
private val DEFAULT_ZONE_TIMEOUT: Duration = 3.seconds

/**
 * [TimeZoneLookup] on Open-Meteo, which resolves the zone of a coordinate (`timezone=auto`), unlike anything on the
 * device. It is the provider that receives the same coordinates for the forecast. Every failure is `null`; nothing
 * about the request or the answer is logged beyond what [OpenMeteoHttpClient] logs (never the query).
 */
internal class OpenMeteoTimeZoneLookup private constructor(
    private val api: OpenMeteoApi,
    private val executor: OpenMeteoCallExecutor,
    private val ioDispatcher: CoroutineDispatcher,
    private val timeout: Duration,
) : TimeZoneLookup {
    override suspend fun zoneAt(coordinates: Coordinates): ZoneId? =
        withContext(ioDispatcher) {
            withTimeoutOrNull(timeout) {
                executor
                    .execute(
                        request = {
                            api.metadata(
                                latitude = OpenMeteoRequest.coordinate(coordinates.latitude),
                                longitude = OpenMeteoRequest.coordinate(coordinates.longitude),
                            )
                        },
                        parse = ::parseZone,
                    ).getOrNull()
            }
        }

    private fun parseZone(body: String): DomainResult<ZoneId, WeatherError> =
        try {
            val value = (Json.parseToJsonElement(body) as? JsonObject)?.get("timezone") as? JsonPrimitive
            val id = value?.takeIf { it.isString }?.content
            if (id == null) unreadable() else DomainResult.Success(ZoneId.of(id))
        } catch (_: SerializationException) {
            unreadable()
        } catch (_: DateTimeException) {
            unreadable()
        }

    private fun unreadable(): DomainResult<ZoneId, WeatherError> = DomainResult.Failure(WeatherError.Parse())

    companion object {
        private const val BASE_URL = "https://api.open-meteo.com/"

        fun create(
            clock: Clock,
            ioDispatcher: CoroutineDispatcher,
            httpClient: OkHttpClient,
        ): OpenMeteoTimeZoneLookup = create(BASE_URL.toHttpUrl(), httpClient, clock, ioDispatcher)

        internal fun create(
            baseUrl: HttpUrl,
            httpClient: OkHttpClient,
            clock: Clock,
            ioDispatcher: CoroutineDispatcher,
            timeout: Duration = DEFAULT_ZONE_TIMEOUT,
        ): OpenMeteoTimeZoneLookup =
            OpenMeteoTimeZoneLookup(
                api =
                    Retrofit
                        .Builder()
                        .baseUrl(baseUrl)
                        // Bound the whole call, body included, so a stalled body cannot outlast the lookup's own timeout.
                        .client(
                            httpClient
                                .sendingEachCallOnce()
                                .newBuilder()
                                .callTimeout(timeout.toJavaDuration())
                                .build(),
                        ).build()
                        .create(OpenMeteoApi::class.java),
                executor = OpenMeteoCallExecutor(clock, pause = { delay(it.toMillis()) }),
                ioDispatcher = ioDispatcher,
                timeout = timeout,
            )
    }
}
