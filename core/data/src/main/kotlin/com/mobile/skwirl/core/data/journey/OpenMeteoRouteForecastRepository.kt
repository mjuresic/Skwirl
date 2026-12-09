package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.data.weather.openmeteo.HourlyLocationResult
import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoForecastClient
import com.mobile.skwirl.core.data.weather.openmeteo.hasWeatherValue
import com.mobile.skwirl.core.domain.journey.CheckpointError
import com.mobile.skwirl.core.domain.journey.CheckpointForecast
import com.mobile.skwirl.core.domain.journey.CheckpointSampler
import com.mobile.skwirl.core.domain.journey.RouteForecastRepository
import com.mobile.skwirl.core.domain.journey.TimedCheckpoint
import com.mobile.skwirl.core.domain.location.coarsened
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.FreshnessPolicy
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicReference

internal typealias RouteBatchFetch =
    suspend (List<Coordinates>, Int, (WeatherError.RateLimited) -> Unit) -> DomainResult<List<HourlyLocationResult>, WeatherError>

/**
 * Session cache for route forecasts. Checkpoints share rows by coarsened request coordinates, and a
 * load in progress owns its calls so cancellation reaches Retrofit. Waiting loads recheck the cache.
 */
class OpenMeteoRouteForecastRepository internal constructor(
    private val fetchBatch: RouteBatchFetch,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
    private val freshnessPolicy: FreshnessPolicy = FreshnessPolicy.Default,
) : RouteForecastRepository {
    constructor(
        client: OpenMeteoForecastClient,
        clock: Clock,
        dispatcher: CoroutineDispatcher,
        freshnessPolicy: FreshnessPolicy = FreshnessPolicy.Default,
    ) : this(client::fetchHourlyBatch, clock, dispatcher, freshnessPolicy)

    private val loadMutex = Mutex()
    private val cache = LinkedHashMap<Coordinates, Cached>()
    private val retryNotBefore = AtomicReference<Instant?>(null)

    override suspend fun load(checkpoints: List<TimedCheckpoint>): DomainResult<List<CheckpointForecast>, CheckpointError> =
        withContext(dispatcher) {
            when {
                checkpoints.size > CheckpointSampler.MAX_CHECKPOINTS -> DomainResult.Failure(CheckpointError.TooManyCheckpoints)
                checkpoints.isEmpty() -> DomainResult.Success(emptyList())
                else -> loadMutex.withLock { DomainResult.Success(loadRoute(checkpoints)) }
            }
        }

    private suspend fun loadRoute(checkpoints: List<TimedCheckpoint>): List<CheckpointForecast> {
        val now = clock.instant()
        val window = RequestWindow.forRoute(checkpoints, now)
        val points = checkpoints.map { it.position.point.coarsened() }
        val uniquePoints = points.distinct()
        cache.values.removeAll { Duration.between(it.retrievedAt, now) >= CACHE_RETENTION }
        val ready =
            uniquePoints
                .mapNotNull { point ->
                    cache[point]?.takeIf { it.reusableFor(window, now) }?.let {
                        remember(point, it)
                        point to it.forecast()
                    }
                }.toMap()
        val missing = uniquePoints.filterNot(ready::containsKey)
        val forecasts = ready + fetchMissing(missing, window)
        return points.map(forecasts::getValue)
    }

    private suspend fun fetchMissing(
        points: List<Coordinates>,
        window: RequestWindow,
    ): Map<Coordinates, CheckpointForecast> =
        coroutineScope {
            // Hold fallbacks through this load even if a successful batch evicts an old cache entry.
            val fallbacks = points.associateWith { cache[it] }
            val forecasts = mutableMapOf<Coordinates, CheckpointForecast>()
            var rateLimit = remainingRateLimit()
            val waves = points.chunked(BATCH_SIZE).chunked(PARALLEL_BATCHES)
            for (wave in waves) {
                val hold = rateLimit
                if (hold != null) {
                    wave.flatten().forEach { forecasts[it] = failWithFallback(fallbacks[it], hold) }
                    continue
                }
                val results = wave.map { batch -> async { fetchBatch(batch, window.days, ::recordRateLimit) } }.awaitAll()
                for ((batch, result) in wave.zip(results)) {
                    when (result) {
                        is DomainResult.Success -> {
                            val retrievedAt = clock.instant()
                            batch.zip(result.value).forEach { (point, location) ->
                                forecasts[point] = cacheLocation(point, location, window, retrievedAt, fallbacks[point])
                            }
                        }

                        is DomainResult.Failure -> {
                            batch.forEach { forecasts[it] = failWithFallback(fallbacks[it], result.error) }
                            rateLimit = remainingRateLimit() ?: (result.error as? WeatherError.RateLimited) ?: rateLimit
                        }
                    }
                }
            }
            forecasts
        }

    private fun recordRateLimit(error: WeatherError.RateLimited) {
        val wait = error.retryAfter?.coerceIn(Duration.ZERO, MAX_RATE_LIMIT_HOLD) ?: DEFAULT_RATE_LIMIT_HOLD
        val until = clock.instant().plus(wait)
        retryNotBefore.updateAndGet { previous -> maxOf(previous ?: until, until) }
    }

    private fun remainingRateLimit(): WeatherError.RateLimited? {
        val until = retryNotBefore.get() ?: return null
        val remaining = Duration.between(clock.instant(), until)
        return if (remaining > Duration.ZERO) WeatherError.RateLimited(retryAfter = remaining) else null
    }

    private fun cacheLocation(
        point: Coordinates,
        location: HourlyLocationResult,
        window: RequestWindow,
        retrievedAt: Instant,
        fallback: Cached?,
    ): CheckpointForecast =
        when (location) {
            is DomainResult.Success -> {
                val hours =
                    location.value.filter {
                        it.time in window.start..window.lastHour && it.time == it.time.truncatedTo(ChronoUnit.HOURS)
                    }
                if (hours.any { it.hasWeatherValue() }) {
                    val forecast = HourlyCheckpointForecast(hours, retrievedAt, freshnessPolicy.forecastExpiresAt(retrievedAt))
                    val entry = Cached(window, retrievedAt, forecast)
                    remember(point, entry)
                    forecast
                } else {
                    failWithFallback(fallback, WeatherError.Parse("no usable hourly forecast data in request window"))
                }
            }

            is DomainResult.Failure -> {
                failWithFallback(fallback, location.error)
            }
        }

    private fun failWithFallback(
        fallback: Cached?,
        error: WeatherError,
    ): CheckpointForecast = fallback?.forecast(error) ?: HourlyCheckpointForecast(refreshError = error)

    private fun remember(
        point: Coordinates,
        entry: Cached,
    ) {
        cache.remove(point)
        cache[point] = entry
        if (cache.size > CheckpointSampler.MAX_CHECKPOINTS) cache.remove(cache.keys.first())
    }

    private data class Cached(
        val window: RequestWindow,
        val retrievedAt: Instant,
        val data: HourlyCheckpointForecast,
    ) {
        fun forecast(error: WeatherError? = null) = data.copy(refreshError = error)

        // A provider can legitimately return a shorter horizon. Reuse the same attempted
        // window while fresh and let sample() report UNKNOWN for the hours actually missing.
        fun reusableFor(
            requested: RequestWindow,
            now: Instant,
        ): Boolean =
            window.start <= requested.start && window.lastHour >= requested.neededThrough &&
                now >= retrievedAt && now < checkNotNull(data.expiresAt)
    }

    private data class RequestWindow(
        val start: Instant,
        val days: Int,
        val neededThrough: Instant,
    ) {
        val lastHour: Instant get() = start.plus(days.toLong(), ChronoUnit.DAYS).minus(1, ChronoUnit.HOURS)

        companion object {
            fun forRoute(
                checkpoints: List<TimedCheckpoint>,
                now: Instant,
            ): RequestWindow {
                val start = now.truncatedTo(ChronoUnit.DAYS)
                val horizon = start.plus(PROVIDER_HORIZON_DAYS, ChronoUnit.DAYS).minus(1, ChronoUnit.HOURS)
                val departure = maxOf(now, checkpoints.minOf { it.arrival }).coerceAtMost(horizon)
                val lastStop = checkpoints.maxOf { maxOf(it.arrival, it.departure) }.coerceAtMost(horizon)
                val end = maxOf(departure.plus(MIN_COVERAGE), lastStop.plus(SLIDER_WINDOW).plus(HOUR))
                val floor = end.truncatedTo(ChronoUnit.HOURS)
                val neededThrough = (if (end == floor) floor else floor.plus(HOUR)).coerceAtMost(horizon)
                return RequestWindow(start, (Duration.between(start, neededThrough).toDays() + 1).toInt(), neededThrough)
            }
        }
    }

    private companion object {
        // Small requests bound URL size and per-request provider work. Each request can retry via the shared client.
        const val BATCH_SIZE = 10
        const val PARALLEL_BATCHES = 2
        const val PROVIDER_HORIZON_DAYS = 16L
        val DEFAULT_RATE_LIMIT_HOLD: Duration = Duration.ofMinutes(1)
        val MAX_RATE_LIMIT_HOLD: Duration = Duration.ofDays(1)
        val CACHE_RETENTION: Duration = Duration.ofDays(7)
        val MIN_COVERAGE: Duration = Duration.ofHours(48)
        val SLIDER_WINDOW: Duration = Duration.ofHours(24)
        val HOUR: Duration = Duration.ofHours(1)
    }
}
