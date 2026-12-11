package com.mobile.skwirl.core.data.search

import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoCallExecutor
import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoHttpClient
import com.mobile.skwirl.core.data.weather.openmeteo.sendingEachCallOnce
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.result.map
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.text.Normalizer
import java.time.Clock
import java.time.Duration
import java.util.Locale

/** The provider rejects a `count` outside 1..100 with HTTP 400. */
private const val MAX_RESULTS = 100

/**
 * Place search backed by the Open-Meteo geocoding API (ADR-0009, Geocoding). Create it with [create].
 *
 * The query is trimmed and sent in Unicode NFC; a blank one returns no places without a request. Minimum query length,
 * debouncing and cancelling obsolete searches belong to the caller. Errors, retries and the budget of three requests
 * are those of the forecast client. The query is user input and is never logged or put into an error.
 *
 * The provider has no proximity parameter and ranks by population, so every search asks for the most candidates it
 * allows and [rankPlaces] orders them on the device: the reference point never leaves it.
 */
class OpenMeteoPlaceSearchRepository private constructor(
    createApi: () -> OpenMeteoGeocodingApi,
    private val ioDispatcher: CoroutineDispatcher,
    private val executor: OpenMeteoCallExecutor,
    private val preferredCountry: () -> String?,
) : PlaceSearchRepository {
    private val api by lazy(createApi)
    private val parser = OpenMeteoGeocodingParser()

    override suspend fun search(
        query: String,
        limit: Int,
        language: String?,
        near: Coordinates?,
    ): DomainResult<List<Place>, WeatherError> = searchWithWarnings(query, limit, language, near).map { it.places }

    internal suspend fun searchWithWarnings(
        query: String,
        limit: Int = PlaceSearchRepository.DEFAULT_LIMIT,
        language: String? = null,
        near: Coordinates? = null,
    ): DomainResult<PlaceSearchResults, WeatherError> {
        val name = Normalizer.normalize(query.trim(), Normalizer.Form.NFC)
        if (name.isEmpty()) return DomainResult.Success(PlaceSearchResults(emptyList()))
        val country = preferredCountry()?.trim()?.takeIf { it.isNotEmpty() }
        val shown = limit.coerceIn(1, MAX_RESULTS)
        return withContext(ioDispatcher) {
            val service = api
            executor.execute(
                request = {
                    service.search(
                        name = name,
                        count = MAX_RESULTS,
                        language = language?.takeIf { it.isNotBlank() },
                    )
                },
                parse = { body ->
                    parser.parse(body).map { PlaceSearchResults(rankPlaces(it.candidates, name, near, country, shown), it.warnings) }
                },
            )
        }
    }

    companion object {
        private const val BASE_URL = "https://geocoding-api.open-meteo.com/"

        /** The device region (ISO 3166-1 alpha-2, such as `HR`), read per search; places there rank a little higher. */
        private val deviceRegion: () -> String? = { Locale.getDefault().country }

        /**
         * @param clock reads a `Retry-After` given as a date.
         * @param ioDispatcher runs requests, parsing and retry waits.
         * @param httpClient defaults to [OpenMeteoHttpClient.create] without logging.
         */
        fun create(
            clock: Clock,
            ioDispatcher: CoroutineDispatcher,
            httpClient: OkHttpClient = OpenMeteoHttpClient.create(),
        ): OpenMeteoPlaceSearchRepository = create(BASE_URL.toHttpUrl(), httpClient, clock, ioDispatcher)

        internal fun create(
            clock: Clock,
            ioDispatcher: CoroutineDispatcher,
            httpClient: () -> OkHttpClient,
        ): OpenMeteoPlaceSearchRepository = create(BASE_URL.toHttpUrl(), clock, ioDispatcher, httpClient = httpClient)

        internal fun create(
            baseUrl: HttpUrl,
            httpClient: OkHttpClient,
            clock: Clock,
            ioDispatcher: CoroutineDispatcher,
            pause: suspend (Duration) -> Unit = { delay(it.toMillis()) },
            preferredCountry: () -> String? = deviceRegion,
        ): OpenMeteoPlaceSearchRepository = create(baseUrl, clock, ioDispatcher, pause, preferredCountry) { httpClient }

        @Suppress("LongParameterList")
        private fun create(
            baseUrl: HttpUrl,
            clock: Clock,
            ioDispatcher: CoroutineDispatcher,
            pause: suspend (Duration) -> Unit = { delay(it.toMillis()) },
            preferredCountry: () -> String? = deviceRegion,
            httpClient: () -> OkHttpClient,
        ): OpenMeteoPlaceSearchRepository =
            OpenMeteoPlaceSearchRepository(
                createApi = {
                    Retrofit
                        .Builder()
                        .baseUrl(baseUrl)
                        .client(httpClient().sendingEachCallOnce())
                        .build()
                        .create(OpenMeteoGeocodingApi::class.java)
                },
                ioDispatcher = ioDispatcher,
                executor = OpenMeteoCallExecutor(clock, pause),
                preferredCountry = preferredCountry,
            )
    }
}
