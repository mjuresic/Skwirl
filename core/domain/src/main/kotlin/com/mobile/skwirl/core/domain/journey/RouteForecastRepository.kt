package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherSource
import java.time.Instant

interface RouteForecastRepository {
    /**
     * Preloads one forecast per checkpoint in input order. Weather failures are carried by the
     * affected entries so a partially covered route stays usable.
     */
    suspend fun load(checkpoints: List<TimedCheckpoint>): DomainResult<List<CheckpointForecast>, CheckpointError>
}

interface CheckpointForecast {
    val source: WeatherSource
    val retrievedAt: Instant?
    val expiresAt: Instant?
    val refreshError: WeatherError?

    /**
     * Samples cached hours at a recalculated checkpoint ETA. A null result means UNKNOWN coverage
     * at that instant. Present rows can still have missing fields.
     */
    fun sample(arrival: Instant): RouteWeatherSample?
}

/**
 * [weather] uses the nearest bucket's timestamp, code, probability and accumulated precipitation.
 * Continuous observations may be interpolated. Evaluate each raw [hazardHours] row independently
 * to retain adjacent hazards and avoid combining evidence from different hours into one observation.
 */
data class RouteWeatherSample(
    val weather: HourlyForecast,
    val hazardHours: List<HourlyForecast>,
)
