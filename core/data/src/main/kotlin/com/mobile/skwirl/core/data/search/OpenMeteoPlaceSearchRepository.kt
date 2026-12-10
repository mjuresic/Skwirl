package com.mobile.skwirl.core.data.search

import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoCallExecutor
import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoHttpClient
import com.mobile.skwirl.core.data.weather.openmeteo.sendingEachCallOnce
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

/** The provider rejects a `count` outside 1..100 with HTTP 400. */
private const val MAX_RESULTS = 100

/**
 * Place search backed by the Open-Meteo geocoding API (ADR-0009, Geocoding). Create it with [create].
 *
 * The query is trimmed and sent in Unicode NFC; a blank one returns no places without a request. Minimum query length,
 * debouncing and cancelling obsolete searches belong to the caller. Errors, retries and the budget of three requests
 * are those of the forecast client. The query is user input and is never logged or put into an error.
 */
class OpenMeteoPlaceSearchRepository private constructor(
    createApi: () -> OpenMeteoGeocodingApi,
    private val ioDispatcher: CoroutineDispatcher,
    private val executor: OpenMeteoCallExecutor,
) : PlaceSearchRepository {
    private val api by lazy(createApi)
    private val parser = OpenMeteoGeocodingParser()

    override suspend fun search(
        query: String,
        limit: Int,
        language: String?,
    ): DomainResult<List<Place>, WeatherError> = searchWithWarnings(query, limit, language).map { it.places }

    internal suspend fun searchWithWarnings(
        query: String,
        limit: Int = PlaceSearchRepository.DEFAULT_LIMIT,
        language: String? = null,
    ): DomainResult<PlaceSearchResults, WeatherError> {
        val name = Normalizer.normalize(query.trim(), Normalizer.Form.NFC)
        if (name.isEmpty()) return DomainResult.Success(PlaceSearchResults(emptyList()))
        return withContext(ioDispatcher) {
            val service = api
            executor.execute(
                request = {
                    service.search(
                        name = name,
                        count = limit.coerceIn(1, MAX_RESULTS),
                        language = language?.takeIf { it.isNotBlank() },
                    )
                },
                parse = { body -> parser.parse(body).map { it.copy(places = it.places.exactNamesFirst(name)) } },
            )
        }
    }

    companion object {
        private const val BASE_URL = "https://geocoding-api.open-meteo.com/"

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
        ): OpenMeteoPlaceSearchRepository = create(baseUrl, clock, ioDispatcher, pause) { httpClient }

        private fun create(
            baseUrl: HttpUrl,
            clock: Clock,
            ioDispatcher: CoroutineDispatcher,
            pause: suspend (Duration) -> Unit = { delay(it.toMillis()) },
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
            )
    }
}

/**
 * The provider ranks fuzzy matches by population, so "Pula" lists Indonesian "Pulau" islands before Pula, Croatia.
 * A stable sort moves places whose name equals the query to the top and keeps the provider order otherwise.
 */
internal fun List<Place>.exactNamesFirst(query: String): List<Place> = sortedByDescending { it.name.equals(query, ignoreCase = true) }
