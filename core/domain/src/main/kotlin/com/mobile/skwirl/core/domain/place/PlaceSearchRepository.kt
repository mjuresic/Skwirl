package com.mobile.skwirl.core.domain.place

import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError

/**
 * Contract for geocoding / place autocomplete search.
 */
interface PlaceSearchRepository {
    /**
     * Searches for places matching [query], ranking places close to [near] higher, as map apps do. [near] is a place
     * the user already chose (never asked for); `null` leaves ranking to the query and the device region. It can be
     * the device's own position, so it is never logged or put into an error.
     *
     * An empty result set is represented as [DomainResult.Success] with `emptyList()`, not [WeatherError.NotFound].
     * Implementations must propagate [kotlinx.coroutines.CancellationException].
     */
    suspend fun search(
        query: String,
        limit: Int = DEFAULT_LIMIT,
        language: String? = null,
        near: Coordinates? = null,
    ): DomainResult<List<Place>, WeatherError>

    companion object {
        const val DEFAULT_LIMIT: Int = 10
    }
}
