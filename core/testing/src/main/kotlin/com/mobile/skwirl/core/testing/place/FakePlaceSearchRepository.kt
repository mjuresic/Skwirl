package com.mobile.skwirl.core.testing.place

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError

/**
 * Recorded invocation of [FakePlaceSearchRepository.search].
 */
data class PlaceSearchRequest(
    val query: String,
    val limit: Int,
    val language: String?,
)

/**
 * In-memory fake [PlaceSearchRepository] for search UI/ViewModel tests.
 */
class FakePlaceSearchRepository(
    private val handler: suspend (PlaceSearchRequest) -> DomainResult<List<Place>, WeatherError> = {
        DomainResult.Success(emptyList())
    },
) : PlaceSearchRepository {
    private val recordedRequests = mutableListOf<PlaceSearchRequest>()

    val requests: List<PlaceSearchRequest>
        get() = recordedRequests.toList()

    override suspend fun search(
        query: String,
        limit: Int,
        language: String?,
    ): DomainResult<List<Place>, WeatherError> {
        val request = PlaceSearchRequest(query = query, limit = limit, language = language)
        recordedRequests += request
        return handler(request)
    }
}
