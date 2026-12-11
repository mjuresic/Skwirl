package com.mobile.skwirl.core.data.local

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastCoverage
import com.mobile.skwirl.core.domain.weather.ForecastFreshness
import kotlinx.coroutines.flow.Flow
import java.time.Duration
import java.time.Instant

/**
 * Distinguishes usable fresh/stale cached forecasts from snapshots whose stored coverage no longer covers the current
 * local hour bucket (SPEC §5.3, ADR-0011).
 */
enum class CacheStatus {
    /** Within both current and forecast expiry windows and covering the current local hour bucket. */
    FRESH,

    /** Past current (15 min) or forecast (60 min) expiry, but still within actual coverage and usable offline. */
    STALE,

    /** Outside actual forecast coverage (no hourly row covers the current local hour bucket); do not present as current. */
    EXPIRED_COVERAGE,
}

/**
 * Retention limits enforced on writes and explicit maintenance runs (SPEC §5.3, ADR-0011).
 *
 * - [maxPlaces]: maximum number of cached places kept by least-recently-used (`lastAccessedAt`, tie-broken by key).
 * - [maxAge]: half-open maximum age `[retrievedAt, retrievedAt + maxAge)`; snapshots with `age >= maxAge` are evicted.
 */
data class CacheRetentionPolicy(
    val maxPlaces: Int = DEFAULT_MAX_PLACES,
    val maxAge: Duration = DEFAULT_MAX_AGE,
) {
    init {
        require(maxPlaces > 0) { "maxPlaces must be positive, was $maxPlaces" }
        require(!maxAge.isNegative && !maxAge.isZero) { "maxAge must be positive, was $maxAge" }
    }

    companion object {
        const val DEFAULT_MAX_PLACES: Int = 20
        const val DEFAULT_MAX_AGE_DAYS: Long = 7L
        val DEFAULT_MAX_AGE: Duration = Duration.ofDays(DEFAULT_MAX_AGE_DAYS)
        val Default: CacheRetentionPolicy = CacheRetentionPolicy()
    }
}

/**
 * Forecast read from [ForecastCache], filtered to the active coverage window and evaluated against the injected
 * [java.time.Clock].
 *
 * Read-time guarantees:
 * - [Forecast.hourly] contains only rows in `[nowBucket, storedCoverage.endInclusive]`.
 * - [Forecast.daily] contains only rows on or after `today` in `forecast.place.timeZone`.
 * - [Forecast.current] is cleared (`null`) whenever no hourly row covers `nowBucket` (past coverage end, before
 *   coverage start, interior gap, or empty hourly series).
 * - [freshness] and [status] describe the returned (filtered) [forecast].
 * - [Forecast.place] is re-labelled to the requested [Place] on rounded-[PlaceKey] hits so callers (such as W-005
 *   building `ForecastSnapshot`) satisfy `forecast.place == place` by default.
 */
data class CachedForecast(
    val placeKey: PlaceKey,
    val forecast: Forecast,
    val freshness: ForecastFreshness,
    val status: CacheStatus,
    val storedCoverage: ForecastCoverage?,
) {
    /** True when the cached forecast covers the current hour bucket ([CacheStatus.FRESH] or [CacheStatus.STALE]). */
    val isWithinCoverage: Boolean
        get() = status != CacheStatus.EXPIRED_COVERAGE
}

/**
 * Bounded, atomic, time-aware local cache for weather forecasts (SPEC §4, §5.3, ADR-0011).
 *
 * All operations are main-safe and propagate [kotlinx.coroutines.CancellationException].
 */
interface ForecastCache {
    /**
     * Observes the cached forecast for [place] (keyed by [PlaceKey.from]). Emits `null` on miss, or a coverage-filtered
     * [CachedForecast] re-labelled with [place] and evaluated at emission time. Crossing an expiry instant due to the
     * passage of time alone does not trigger a new emission; callers must re-evaluate [Forecast.evaluateFreshness] with
     * their own injected `Clock`.
     */
    fun observe(place: Place): Flow<CachedForecast?>

    /**
     * One-shot read of the cached forecast for [place], updating LRU access recency if present and re-labelling the
     * returned forecast with [place].
     */
    suspend fun get(place: Place): CachedForecast?

    /**
     * Atomically replaces the cached forecast for [place] in a single database transaction and enforces retention bounds
     * (including max-age eviction across all keys, including [place]). Readers observing [observe] or calling [get]
     * never see partially deleted or half-inserted rows.
     */
    suspend fun replace(
        place: Place,
        forecast: Forecast,
    )

    /**
     * Removes the cached place and its forecast snapshot (cascading to hourly and daily rows).
     */
    suspend fun delete(place: Place)

    /** Removes every cached place and forecast (cascading to hourly and daily rows). Saved places are not touched. */
    suspend fun clear()

    /** Whether any forecast is cached. */
    fun observeHasForecasts(): Flow<Boolean>

    /**
     * Evicts all cached places whose snapshot age is `>= maxAge` at [now] and trims any remaining places beyond
     * `maxPlaces` by LRU order. Returns the number of evicted places.
     */
    suspend fun evictBeyondRetention(now: Instant): Int

    /**
     * Returns the number of places currently stored in the cache.
     */
    suspend fun cachedPlaceCount(): Int
}
