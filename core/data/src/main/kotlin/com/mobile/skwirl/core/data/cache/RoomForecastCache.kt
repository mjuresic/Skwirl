package com.mobile.skwirl.core.data.cache

import androidx.room.withTransaction
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.FreshnessPolicy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant

/**
 * Room-backed [ForecastCache] implementation (ADR-0011).
 *
 * Every write replaces the place's snapshot and series atomically inside a single SQLite transaction, and every read
 * filters out hours outside the active coverage window `[nowBucket, storedCoverage.endInclusive]` and past local dates.
 */
internal class RoomForecastCache(
    private val database: SkwirlWeatherDatabase,
    private val clock: Clock,
    private val ioDispatcher: CoroutineDispatcher,
    private val retentionPolicy: CacheRetentionPolicy = CacheRetentionPolicy.Default,
    private val freshnessPolicy: FreshnessPolicy? = null,
) : ForecastCache {
    private val forecastDao: ForecastCacheDao = database.forecastCacheDao()
    private val retentionDao: ForecastRetentionDao = database.forecastRetentionDao()

    override fun observe(place: Place): Flow<CachedForecast?> {
        val key = PlaceKey.from(place)
        return flow {
            forecastDao.touchPlace(key.value, clock.instant().toEpochMilli())
            emitAll(
                forecastDao
                    .observeSnapshot(key.value)
                    .distinctUntilChanged { previous, current ->
                        previous?.hasSameContentAs(current) ?: (current == null)
                    }.map { entity ->
                        entity?.toCachedForecast(
                            requestedPlace = place,
                            clock = clock,
                            freshnessPolicy = freshnessPolicy,
                        )
                    },
            )
        }.flowOn(ioDispatcher)
    }

    override suspend fun get(place: Place): CachedForecast? =
        withContext(ioDispatcher) {
            val key = PlaceKey.from(place)
            val snapshot =
                database.withTransaction {
                    val current = forecastDao.getSnapshot(key.value) ?: return@withTransaction null
                    forecastDao.touchPlace(key.value, clock.instant().toEpochMilli())
                    current
                }
            snapshot?.toCachedForecast(
                requestedPlace = place,
                clock = clock,
                freshnessPolicy = freshnessPolicy,
            )
        }

    override suspend fun replace(
        place: Place,
        forecast: Forecast,
    ) {
        val placeKey = PlaceKey.from(place)
        val forecastKey = PlaceKey.from(forecast.place)
        require(placeKey == forecastKey) {
            "Forecast place key must match target place key"
        }
        withContext(ioDispatcher) {
            val now = clock.instant()
            val batch = toWriteBatch(place, forecast, placeKey, accessedAt = now)
            val ageCutoffEpochMs = now.minus(retentionPolicy.maxAge).toEpochMilli()
            database.withTransaction {
                forecastDao.replaceForecast(batch)
                retentionDao.evictBeyondRetention(
                    ageCutoffEpochMs = ageCutoffEpochMs,
                    maxPlaces = retentionPolicy.maxPlaces,
                )
            }
        }
    }

    override suspend fun delete(place: Place) {
        withContext(ioDispatcher) {
            forecastDao.deletePlace(PlaceKey.from(place).value)
        }
    }

    override suspend fun clear() {
        withContext(ioDispatcher) {
            retentionDao.deleteAllPlaces()
        }
    }

    override fun observeHasForecasts(): Flow<Boolean> =
        retentionDao
            .observePlaceCount()
            .map { it > 0 }
            .distinctUntilChanged()
            .flowOn(ioDispatcher)

    override suspend fun evictBeyondRetention(now: Instant): Int =
        withContext(ioDispatcher) {
            val ageCutoffEpochMs = now.minus(retentionPolicy.maxAge).toEpochMilli()
            retentionDao.evictBeyondRetention(
                ageCutoffEpochMs = ageCutoffEpochMs,
                maxPlaces = retentionPolicy.maxPlaces,
            )
        }

    override suspend fun cachedPlaceCount(): Int =
        withContext(ioDispatcher) {
            retentionDao.countPlaces()
        }
}
