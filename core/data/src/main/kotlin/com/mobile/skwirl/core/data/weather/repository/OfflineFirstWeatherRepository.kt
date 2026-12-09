package com.mobile.skwirl.core.data.weather.repository

import android.database.sqlite.SQLiteException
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
import com.mobile.skwirl.core.domain.weather.ForecastClearFailure
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.ForecastStorage
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [WeatherRepository] with [ForecastCache] as the single source of truth (ADR-0011, "Repository policy").
 *
 * - Collecting [observeForecast] emits what is cached, then refreshes a missing, stale or out-of-coverage forecast once.
 *   There is no timer: a later collection or [refresh] is what tries again.
 * - A failed refresh leaves the cache untouched and is reported as `lastError` while the place stays observed.
 * - Storage exceptions do not end the flow. They are `lastError = Unknown("Storage failure: <class>")`, the content
 *   already shown is kept, and the cache is subscribed again when the next refresh starts or ends.
 * - Retention is enforced by [ForecastCache.replace] itself, so nothing is evicted separately here.
 * - [clear] empties the cache; a refresh asked for before it never writes afterwards.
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
    ) : WeatherRepository,
        ForecastStorage {
        private val refreshes = RefreshCoordinator(applicationScope, clock)

        /** Orders cache writes against [clear], so nothing fetched before a clear lands after it. */
        private val writes = Mutex()

        /** Guarded by [writes] for writing; read without it when a refresh is asked for. */
        @Volatile
        private var erasures = 0L
        private val cleared = MutableStateFlow(0L)

        override val clears = cleared.asStateFlow()

        override val hasForecasts: Flow<Boolean> =
            cache
                .observeHasForecasts()
                // Unreadable is not empty: clearing stays on offer.
                .catch { failure -> if (failure is SQLiteException) emit(true) else throw failure }

        override suspend fun clear() {
            withContext(NonCancellable) {
                writes.withLock {
                    try {
                        cache.clear()
                    } catch (_: SQLiteException) {
                        throw ForecastClearFailure()
                    }
                    erasures++
                    refreshes.forget()
                }
                cleared.update { it + 1 }
            }
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        override fun observeForecast(place: Place): Flow<ForecastSnapshot> =
            flow {
                val key = PlaceKey.from(place)
                refreshes.observing(key) {
                    val initial = catching({ CacheRead.Failed(storageError(it)) }) { CacheRead.Content(cache.get(place)) }
                    val isFresh = initial is CacheRead.Content && initial.cached?.status == CacheStatus.FRESH
                    // The first snapshot is the cache as found plus the refresh decision, however fast that refresh is.
                    val decided =
                        if (isFresh) refreshes.currentStatus(key) else startRefresh(place, RefreshTrigger.AUTOMATIC).status
                    var shown = snapshotOf(place, initial, decided, previous = null, clock)
                    emit(shown)
                    refreshes
                        .status(key)
                        // Subscribing anew for every status means its data is never older than the status.
                        .flatMapLatest { status -> cacheReads(place).map { status to it } }
                        // Fatal failures are rethrown here, in the collector's coroutine, before a pair can be dropped.
                        .map { (status, read) -> status to read.getOrThrow() }
                        // An outdated pair is dropped: the newer status has its own subscription.
                        .filter { (status, _) -> status == refreshes.currentStatus(key) }
                        .collect { (status, read) ->
                            shown = snapshotOf(place, read, status, previous = shown, clock)
                            emit(shown)
                        }
                }
            }.distinctUntilChanged { old, new -> old.hasSameContentAs(new) }

        /** Fetches even when the cache is fresh, except inside a 429 `Retry-After` window. */
        override suspend fun refresh(place: Place): DomainResult<Forecast, WeatherError> =
            // The shared result carries the place of whoever started it.
            startRefresh(place, RefreshTrigger.EXPLICIT).result.await().map { it.copy(place = place) }

        /** Fetches on an automatic trigger, respecting both explicit `Retry-After` holds and cooldown holds. */
        override suspend fun refreshAutomatically(place: Place): DomainResult<Forecast, WeatherError> =
            startRefresh(place, RefreshTrigger.AUTOMATIC).result.await().map { it.copy(place = place) }

        private fun startRefresh(
            place: Place,
            trigger: RefreshTrigger,
        ): PendingRefresh {
            // Taken now, not when the work runs: a clear in between also covers this request.
            val askedAfter = erasures
            return refreshes.refresh(PlaceKey.from(place), trigger) { fetchAndStore(place, askedAfter) }
        }

        /**
         * Cancellation and `Error`s raised by the cache travel as values: thrown inside the `flatMapLatest` child, a
         * cancellation would end only that child. Cancelling the subscription itself does not pass through `catch`.
         */
        private fun cacheReads(place: Place): Flow<Result<CacheRead>> =
            // Deferred, so that a throwing `observe` call is caught like a failing stream.
            flow { emitAll(cache.observe(place)) }
                .map { Result.success<CacheRead>(CacheRead.Content(it)) }
                .catch { failure ->
                    emit(
                        if (failure is Exception && failure !is CancellationException) {
                            Result.success(CacheRead.Failed(storageError(failure)))
                        } else {
                            Result.failure(failure)
                        },
                    )
                }

        private suspend fun fetchAndStore(
            place: Place,
            askedAfter: Long,
        ): DomainResult<Forecast, WeatherError> {
            // A refresh nobody awaits must still end in a typed error.
            val fetched: DomainResult<RemoteForecast, WeatherError> =
                catching({ DomainResult.Failure(WeatherError.Unknown(it.javaClass.simpleName)) }) {
                    remote.fetchForecast(place)
                }
            return when (fetched) {
                is DomainResult.Success -> {
                    catching({ DomainResult.Failure(storageError(it)) }) {
                        writes.withLock {
                            if (askedAfter == erasures) {
                                store(place, fetched.value)
                            } else {
                                DomainResult.Failure(WeatherError.NotFound("Cleared while refreshing"))
                            }
                        }
                    }
                }

                is DomainResult.Failure -> {
                    fetched
                }
            }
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
            return readBack(place)
        }

        /** Retention or a concurrent delete may already have removed a write; success is only what observers can read. */
        private suspend fun readBack(place: Place): DomainResult<Forecast, WeatherError> =
            cache.get(place)?.let { DomainResult.Success(it.forecast) }
                ?: DomainResult.Failure(WeatherError.NotFound("Fetched forecast not cached"))

        // The one place exceptions become values. Messages are dropped because they may quote the request.
        @Suppress("TooGenericExceptionCaught")
        private suspend fun <T> catching(
            onFailure: (Exception) -> T,
            block: suspend () -> T,
        ): T =
            try {
                block()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                onFailure(failure)
            }
    }
