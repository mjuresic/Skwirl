package com.mobile.skwirl.core.data.cache

import android.database.sqlite.SQLiteException
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.SavedForecastReader
import com.mobile.skwirl.core.domain.place.SavedForecasts
import com.mobile.skwirl.core.domain.place.libraryKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import java.time.Clock

/**
 * The saved rows' forecasts in one read-only Room observation (one query for every visible place, re-run only when the
 * cache changes). It never touches `last_accessed_at`, so listing a place neither invalidates other observers nor keeps
 * an unopened place in the LRU cache. A storage failure becomes [SavedForecasts.Unavailable] and the read is retried
 * after [retryDelayMs]; cancellation is never caught.
 */
internal class RoomSavedForecastReader(
    database: SkwirlWeatherDatabase,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
    private val retryDelayMs: Long = RETRY_DELAY_MS,
) : SavedForecastReader {
    private val dao = database.savedForecastDao()

    override fun observe(places: List<Place>): Flow<SavedForecasts> {
        val covered = places.mapTo(LinkedHashSet()) { it.libraryKey() }
        if (places.isEmpty()) return flowOf(SavedForecasts.Read(covered, emptyMap()))
        val keys = places.map { PlaceKey.from(it).value }.distinct()
        return dao
            .observeSnapshots(keys)
            // Only content matters: another screen touching a place's access time is not a change here.
            .distinctUntilChanged { old, new -> sameContent(old, new) }
            .map<List<CachedPlaceWithForecast>, SavedForecasts> { rows ->
                val byKey = rows.associateBy { it.place.placeKey }
                val forecasts =
                    places
                        .mapNotNull { place ->
                            byKey[PlaceKey.from(place).value]
                                ?.toCachedForecast(requestedPlace = place, clock = clock, freshnessPolicy = null)
                                ?.let { place.libraryKey() to it.forecast }
                        }.toMap()
                SavedForecasts.Read(covered, forecasts)
            }.retryWhen { cause, attempt ->
                if (cause !is SQLiteException) return@retryWhen false
                emit(SavedForecasts.Unavailable)
                // Capped exponential backoff: 5 s, 10 s, 20 s, 40 s, then every 60 s while the list stays on screen.
                delay(minOf(retryDelayMs shl attempt.coerceAtMost(MAX_BACKOFF_SHIFT).toInt(), MAX_RETRY_DELAY_MS))
                true
            }.flowOn(dispatcher)
    }

    private fun sameContent(
        old: List<CachedPlaceWithForecast>,
        new: List<CachedPlaceWithForecast>,
    ): Boolean {
        if (old.size != new.size) return false
        val previous = old.associateBy { it.place.placeKey }
        return new.all { it.hasSameContentAs(previous[it.place.placeKey]) }
    }

    private companion object {
        const val RETRY_DELAY_MS = 5_000L
        const val MAX_RETRY_DELAY_MS = 60_000L
        const val MAX_BACKOFF_SHIFT = 4L
    }
}
