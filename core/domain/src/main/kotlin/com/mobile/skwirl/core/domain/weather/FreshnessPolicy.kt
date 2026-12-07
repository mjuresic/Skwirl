package com.mobile.skwirl.core.domain.weather

import java.time.Duration
import java.time.Instant

/**
 * Configurable freshness thresholds for cached weather data (SPEC §5.3, ADR-0008).
 *
 * Defaults: 15 minutes for the current conditions block, 60 minutes for hourly/daily forecast series.
 */
data class FreshnessPolicy(
    val currentMaxAge: Duration = DEFAULT_CURRENT_MAX_AGE,
    val forecastMaxAge: Duration = DEFAULT_FORECAST_MAX_AGE,
) {
    init {
        require(!currentMaxAge.isNegative && !currentMaxAge.isZero) {
            "currentMaxAge must be positive, was $currentMaxAge"
        }
        require(!forecastMaxAge.isNegative && !forecastMaxAge.isZero) {
            "forecastMaxAge must be positive, was $forecastMaxAge"
        }
    }

    fun currentExpiresAt(retrievedAt: Instant): Instant = retrievedAt.plus(currentMaxAge)

    fun forecastExpiresAt(retrievedAt: Instant): Instant = retrievedAt.plus(forecastMaxAge)

    companion object {
        private const val DEFAULT_CURRENT_MINUTES: Long = 15L
        private const val DEFAULT_FORECAST_MINUTES: Long = 60L

        val DEFAULT_CURRENT_MAX_AGE: Duration = Duration.ofMinutes(DEFAULT_CURRENT_MINUTES)
        val DEFAULT_FORECAST_MAX_AGE: Duration = Duration.ofMinutes(DEFAULT_FORECAST_MINUTES)
        val Default: FreshnessPolicy = FreshnessPolicy()
    }
}

/**
 * Point-in-time freshness evaluation of a [Forecast] against an injected [java.time.Clock].
 *
 * - [isCurrentStale] is `false` when [Forecast.current] is absent so UI staleness falls back to the 60-minute
 *   [isForecastStale] rule when only hourly/daily content is displayed.
 * - [isBeyondCoverage] is `true` when no hourly entry covers the current hour bucket in the place's time zone.
 */
data class ForecastFreshness(
    val evaluatedAt: Instant,
    val age: Duration,
    val isCurrentStale: Boolean,
    val isForecastStale: Boolean,
    val isBeyondCoverage: Boolean,
) {
    val isStale: Boolean
        get() = isCurrentStale || isForecastStale
}
