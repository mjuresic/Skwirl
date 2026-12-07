package com.mobile.skwirl.core.domain.weather

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import kotlinx.coroutines.flow.Flow

/**
 * Snapshot emitted by [WeatherRepository.observeForecast], combining cached forecast content, freshness evaluation,
 * in-flight refresh state, and any last refresh error so cached data remains usable on transient failures.
 */
data class ForecastSnapshot(
    val place: Place,
    val forecast: Forecast?,
    val freshness: ForecastFreshness?,
    val isRefreshing: Boolean = false,
    val lastError: WeatherError? = null,
) {
    init {
        require((forecast == null) == (freshness == null)) {
            "freshness must be present if and only if forecast is present"
        }
    }
}

/**
 * Offline-first contract for observing and refreshing forecasts for a [Place].
 */
interface WeatherRepository {
    /**
     * Observes cached forecast snapshots for [place], emitting immediately when cached data exists together with
     * freshness status, refresh progress, and any last refresh error.
     */
    fun observeForecast(place: Place): Flow<ForecastSnapshot>

    /**
     * Requests a fresh forecast for [place] from the remote provider and updates the cache atomically on success.
     * Implementations must propagate [kotlinx.coroutines.CancellationException].
     */
    suspend fun refresh(place: Place): DomainResult<Forecast, WeatherError>
}
