package com.mobile.skwirl.core.data.weather.repository

import com.mobile.skwirl.core.data.cache.CacheStatus
import com.mobile.skwirl.core.data.cache.ForecastCache
import com.mobile.skwirl.core.data.cache.PlaceKey
import com.mobile.skwirl.core.data.di.ApplicationScope
import com.mobile.skwirl.core.data.weather.ForecastRemoteDataSource
import com.mobile.skwirl.core.data.weather.RemoteForecast
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.result.map
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [WeatherRepository] with [ForecastCache] as the single source of truth (ADR-0011, "Repository policy").
 *
 * - Collecting [observeForecast] refreshes a missing, stale or out-of-coverage forecast once. There is no timer: a later
 *   collection or [refresh] is what tries again.
 * - A failed refresh leaves the cache untouched and is reported as `lastError` until the next attempt.
 * - Retention is enforced by [ForecastCache.replace] itself, so nothing is evicted separately here.
 *
 * Main-safety comes from the cache and the remote data source; refreshes run in the application scope.
 */
@Singleton
internal class OfflineFirstWeatherRepository
    @Inject
    constructor(
        private val remote: ForecastRemoteDataSource,
        private val cache: ForecastCache,
        private val clock: Clock,
        @ApplicationScope applicationScope: CoroutineScope,
    ) : WeatherRepository {
        private val refreshes = RefreshCoordinator(applicationScope, clock)

        override fun observeForecast(place: Place): Flow<ForecastSnapshot> =
            flow {
                val key = PlaceKey.from(place)
                // Started before the first emission, so a cache miss is never reported as idle.
                if (cache.get(place)?.status != CacheStatus.FRESH) {
                    startRefresh(place, RefreshTrigger.AUTOMATIC)
                }
                emitAll(
                    // Both flows only signal a change. The status is read first and the cache second, because Room may
                    // announce a write after the refresh has ended and the two flows are not ordered with each other.
                    combine(cache.observe(place), refreshes.status(key)) { _, _ -> }
                        .map { snapshot(place, refreshes.currentStatus(key)) }
                        .distinctUntilChanged { old, new -> old.hasSameContentAs(new) },
                )
            }

        /** Fetches even when the cache is fresh, except inside a 429 `Retry-After` window. */
        override suspend fun refresh(place: Place): DomainResult<Forecast, WeatherError> =
            // The shared result carries the place of whoever started it.
            startRefresh(place, RefreshTrigger.EXPLICIT).await().map { it.copy(place = place) }

        private fun startRefresh(
            place: Place,
            trigger: RefreshTrigger,
        ) = refreshes.refresh(PlaceKey.from(place), trigger) { fetchAndStore(place) }

        private suspend fun snapshot(
            place: Place,
            status: RefreshStatus,
        ): ForecastSnapshot {
            val cached = cache.get(place)
            // Nothing cached, nothing running and no failure means the entry was removed while being observed.
            val removed = cached == null && !status.isRefreshing && status.lastError == null
            return ForecastSnapshot(
                place = place,
                forecast = cached?.forecast,
                freshness = cached?.freshness,
                isRefreshing = status.isRefreshing,
                lastError = if (removed) WeatherError.NotFound("No cached forecast") else status.lastError,
            )
        }

        // A refresh nobody awaits must still end in a typed error; messages are dropped as they may quote the request.
        @Suppress("TooGenericExceptionCaught")
        private suspend fun fetchAndStore(place: Place): DomainResult<Forecast, WeatherError> =
            try {
                when (val result = remote.fetchForecast(place)) {
                    is DomainResult.Success -> store(place, result.value)
                    is DomainResult.Failure -> result
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                DomainResult.Failure(WeatherError.Unknown(failure.javaClass.simpleName))
            }

        private suspend fun store(
            place: Place,
            remoteForecast: RemoteForecast,
        ): DomainResult<Forecast, WeatherError> {
            val fetched = remoteForecast.forecast
            val cached = if (remoteForecast.warnings.isEmpty()) null else cache.get(place)
            if (cached != null && PartialForecastPolicy.keepCached(cached.forecast, fetched, clock)) {
                return DomainResult.Failure(WeatherError.Parse("Partial forecast discarded"))
            }
            cache.replace(place, fetched)
            return DomainResult.Success(cache.get(place)?.forecast ?: fetched)
        }

        /** Ignores when freshness was evaluated: the passage of time alone must not produce a new emission. */
        private fun ForecastSnapshot.hasSameContentAs(other: ForecastSnapshot): Boolean =
            forecast == other.forecast &&
                isRefreshing == other.isRefreshing &&
                lastError == other.lastError &&
                freshness?.isCurrentStale == other.freshness?.isCurrentStale &&
                freshness?.isForecastStale == other.freshness?.isForecastStale &&
                freshness?.isBeyondCoverage == other.freshness?.isBeyondCoverage
    }
