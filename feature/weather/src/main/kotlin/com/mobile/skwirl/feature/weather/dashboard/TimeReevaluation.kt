package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transformLatest
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Repeats the latest snapshot whenever time alone may change what is shown, because the repository does not
 * (`WeatherRepository.observeForecast`): at every full minute (local time, current hour), at the next displayed age
 * transition, and at the forecast's expiry instants (staleness). Snapshots without a cached forecast have no
 * time-dependent text and are emitted once without scheduling a timer.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<ForecastSnapshot>.repeatedAsTimePasses(clock: Clock): Flow<ForecastSnapshot> =
    transformLatest { snapshot ->
        val forecast = snapshot.forecast
        if (forecast == null) {
            emit(snapshot)
            return@transformLatest
        }
        while (true) {
            emit(snapshot)
            delay(millisUntilNextChange(forecast, clock.instant()))
        }
    }

private fun millisUntilNextChange(
    forecast: Forecast,
    now: Instant,
): Long {
    val nextMinute = now.truncatedTo(ChronoUnit.MINUTES).plus(1, ChronoUnit.MINUTES)
    val next =
        listOfNotNull(
            forecast.currentExpiresAt,
            forecast.forecastExpiresAt,
            nextAgeBoundary(forecast.retrievedAt, now),
        ).filter { it.isAfter(now) && it.isBefore(nextMinute) }
            .minOrNull() ?: nextMinute
    // At least one: a sub-millisecond remainder must not turn into a busy loop.
    return Duration.between(now, next).toMillis().coerceAtLeast(1)
}

/** Next instant at which [ageOf] changes unit or amount, so non-whole-minute retrievals tick on time. */
private fun nextAgeBoundary(
    retrievedAt: Instant,
    now: Instant,
): Instant {
    val rawAge = Duration.between(retrievedAt, now)
    return when {
        rawAge.isNegative -> retrievedAt
        rawAge.toHours() < 1 -> retrievedAt.plus(rawAge.toMinutes() + 1, ChronoUnit.MINUTES)
        rawAge.toDays() < 1 -> retrievedAt.plus(rawAge.toHours() + 1, ChronoUnit.HOURS)
        else -> retrievedAt.plus(rawAge.toDays() + 1, ChronoUnit.DAYS)
    }
}
