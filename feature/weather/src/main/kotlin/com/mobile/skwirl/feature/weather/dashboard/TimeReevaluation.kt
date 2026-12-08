package com.mobile.skwirl.feature.weather.dashboard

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
 * (`WeatherRepository.observeForecast`): at every full minute (local time, age, current hour) and at the forecast's
 * expiry instants (staleness).
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<ForecastSnapshot>.repeatedAsTimePasses(clock: Clock): Flow<ForecastSnapshot> =
    transformLatest { snapshot ->
        while (true) {
            emit(snapshot)
            delay(millisUntilNextChange(snapshot, clock.instant()))
        }
    }

private fun millisUntilNextChange(
    snapshot: ForecastSnapshot,
    now: Instant,
): Long {
    val nextMinute = now.truncatedTo(ChronoUnit.MINUTES).plus(1, ChronoUnit.MINUTES)
    val next =
        listOfNotNull(snapshot.forecast?.currentExpiresAt, snapshot.forecast?.forecastExpiresAt)
            .filter { it.isAfter(now) && it.isBefore(nextMinute) }
            .minOrNull() ?: nextMinute
    // At least one: a sub-millisecond remainder must not turn into a busy loop.
    return Duration.between(now, next).toMillis().coerceAtLeast(1)
}
