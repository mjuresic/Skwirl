package com.mobile.skwirl.core.domain.weather

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import kotlinx.coroutines.flow.Flow

/**
 * Snapshot emitted by [WeatherRepository.observeForecast], combining cached forecast content, freshness evaluation,
 * in-flight refresh state, and any last refresh error so cached data remains usable on transient failures.
 *
 * Invariants:
 * - [freshness] is non-null if and only if [forecast] is non-null.
 * - Whenever [forecast] is non-null, `forecast.place == place`.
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
        require(forecast == null || forecast.place == place) {
            "Forecast place (${forecast?.place?.name}) must match snapshot place (${place.name})"
        }
    }
}

/**
 * Offline-first contract for observing and refreshing forecasts for a [Place].
 */
interface WeatherRepository {
    /**
     * Observes forecast snapshots for [place].
     *
     * Emission contract:
     * - **Cache hit:** emits the cached [Forecast] immediately with its [ForecastFreshness] evaluated at emission
     *   time, plus `isRefreshing` / `lastError` reflecting any background refresh triggered by staleness policy.
     * - **Cache miss:** emits an initial snapshot with `forecast = null`, `freshness = null`, and `isRefreshing = true`
     *   (or `isRefreshing = false` with `lastError` if the initial load fails without cache), followed by updates as
     *   cache writes or refresh attempts settle.
     * - **Time-based expiry:** crossing [Forecast.currentExpiresAt] or [Forecast.forecastExpiresAt] due to the passage
     *   of time alone does **not** trigger a new emission. Consumers rendering live staleness indicators or ticking
     *   ages must re-evaluate [Forecast.evaluateFreshness] using their own injected [java.time.Clock].
     */
    fun observeForecast(place: Place): Flow<ForecastSnapshot>

    /**
     * Requests a fresh forecast for [place] from the remote provider and updates the cache atomically on success.
     * Implementations must propagate [kotlinx.coroutines.CancellationException].
     */
    suspend fun refresh(place: Place): DomainResult<Forecast, WeatherError>

    /**
     * Requests a fresh forecast for [place] on behalf of an automatic trigger (such as connectivity returning).
     * Unlike [refresh], automatic triggers respect all rate-limit holds, including short cooldowns without a
     * `Retry-After` header. Implementations must propagate [kotlinx.coroutines.CancellationException].
     */
    suspend fun refreshAutomatically(place: Place): DomainResult<Forecast, WeatherError> = refresh(place)
}
