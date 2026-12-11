package com.mobile.skwirl.core.data.weather.repository

import com.mobile.skwirl.core.data.local.CachedForecast
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.WeatherError
import java.time.Clock

/** What the cache answered: its content, or that it could not be read. */
internal sealed interface CacheRead {
    data class Content(
        val cached: CachedForecast?,
    ) : CacheRead

    data class Failed(
        val error: WeatherError,
    ) : CacheRead
}

/** The class name only: storage messages may quote keys, and keys contain coordinates. */
internal fun storageError(failure: Exception): WeatherError = WeatherError.Unknown("Storage failure: ${failure.javaClass.simpleName}")

/**
 * Combines a cache answer with the refresh [status]. When the cache could not be read, the forecast of the [previous]
 * snapshot is kept and its freshness re-evaluated.
 */
internal fun snapshotOf(
    place: Place,
    read: CacheRead,
    status: RefreshStatus,
    previous: ForecastSnapshot?,
    clock: Clock,
): ForecastSnapshot =
    when (read) {
        is CacheRead.Content -> {
            val cached = read.cached
            // Nothing cached, running or failed means the entry was removed while being observed.
            val removed = cached == null && !status.isRefreshing && status.lastError == null
            ForecastSnapshot(
                place = place,
                forecast = cached?.forecast,
                freshness = cached?.freshness,
                isRefreshing = status.isRefreshing,
                lastError = if (removed) WeatherError.NotFound("No cached forecast") else status.lastError,
            )
        }

        is CacheRead.Failed -> {
            // As in a cache read, current conditions are not shown once no hourly row covers now.
            val kept = previous?.forecast?.let { if (it.currentHourForecast(clock) == null) it.copy(current = null) else it }
            ForecastSnapshot(
                place = place,
                forecast = kept,
                freshness = kept?.evaluateFreshness(clock),
                isRefreshing = status.isRefreshing,
                lastError = read.error,
            )
        }
    }

/** Ignores when freshness was evaluated: the passage of time alone must not produce a new emission. */
internal fun ForecastSnapshot.hasSameContentAs(other: ForecastSnapshot): Boolean =
    forecast == other.forecast &&
        isRefreshing == other.isRefreshing &&
        lastError == other.lastError &&
        freshness?.isCurrentStale == other.freshness?.isCurrentStale &&
        freshness?.isForecastStale == other.freshness?.isForecastStale &&
        freshness?.isBeyondCoverage == other.freshness?.isBeyondCoverage
