package com.mobile.skwirl.feature.weather.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.domain.network.NetworkMonitor
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.PlaceLibraryProblem
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import com.mobile.skwirl.core.domain.place.SavedForecastReader
import com.mobile.skwirl.core.domain.place.SavedForecasts
import com.mobile.skwirl.core.domain.place.libraryKey
import com.mobile.skwirl.feature.weather.dashboard.LocaleProvider
import com.mobile.skwirl.feature.weather.dashboard.PresentationDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

private const val MINUTE_MS = 60_000L
private const val STOP_TIMEOUT_MS = 5_000L

/**
 * Stops 5 s after the last collector leaves and forgets the cached value at once, so a sheet or pane shown again never
 * renders rows, selection or saved state from before (it starts from Loading / null until Room emits).
 */
private val whileShown = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS, replayExpirationMillis = 0L)

/** [clock]'s instant now and then at the start of every minute, so local times and ages stay current. */
internal fun minuteTicks(clock: Clock): Flow<Instant> =
    flow {
        while (true) {
            val now = clock.instant()
            emit(now)
            delay(MINUTE_MS - Math.floorMod(now.toEpochMilli(), MINUTE_MS))
        }
    }

/**
 * Saved places with their cached mini forecasts (SCREENS.md §3), the app bar's save state, and the library actions.
 * Rows are built off the main thread, once per change or minute, as immutable values: a row's summary is mapped from
 * that row's place only. Reads the cache only (read-only, one observation for all rows); it never schedules a provider
 * request. Library writes are serialized by the library, in call order.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SavedPlacesViewModel
    @Inject
    constructor(
        private val library: PlaceLibrary,
        private val forecasts: SavedForecastReader,
        networkMonitor: NetworkMonitor,
        private val clock: Clock,
        private val locale: LocaleProvider,
        @PresentationDispatcher private val dispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        val problem: StateFlow<PlaceLibraryProblem?> = library.problem

        /** `true` while the device has no validated internet connection (SCREENS.md §3 "Offline" line). */
        val isOffline: StateFlow<Boolean> =
            networkMonitor.isOnline
                .map { !it }
                .distinctUntilChanged()
                .stateIn(viewModelScope, whileShown, false)

        private val savedPlaces: SharedFlow<List<Place>> =
            library.saved.shareIn(viewModelScope, whileShown, replay = 1)

        private val chosen: SharedFlow<Place?> =
            library.selected.shareIn(viewModelScope, whileShown, replay = 1)

        val selected: StateFlow<Place?> = chosen.stateIn(viewModelScope, whileShown, null)

        /**
         * One read-only cache observation per set of saved places: selecting or reordering a place does not restart it;
         * only saving or removing one does.
         */
        private val cached: Flow<SavedForecasts> =
            savedPlaces
                .map { places -> places.sortedBy { it.libraryKey() } }
                .distinctUntilChanged { old, new -> old.map { it.libraryKey() } == new.map { it.libraryKey() } }
                .flatMapLatest(forecasts::observe)

        private val content: Flow<SavedPlacesUi> =
            combine(savedPlaces, chosen, cached, minuteTicks(clock), locale.changes) { places, chosen, cached, now, locale ->
                when (cached) {
                    // Rows wait for their own cache read, so no row says "No forecast saved" before it is known.
                    is SavedForecasts.Read -> {
                        if (places.any { it.libraryKey() !in cached.covered }) {
                            null
                        } else {
                            val list = places.map { cached.forecasts[it.libraryKey()] }
                            SavedPlacesUi.Content(savedRows(places, chosen, list, now, locale))
                        }
                    }

                    SavedForecasts.Unavailable -> {
                        SavedPlacesUi.Content(savedRows(places, chosen, emptyList(), now, locale, forecastsReadable = false))
                    }
                }
            }.filterNotNull()
                .flowOn(dispatcher)

        /** A failed library read always shows as the error state (with Retry), also after rows were shown. */
        val state: StateFlow<SavedPlacesUi> =
            combine(content.onStart { emit(SavedPlacesUi.Loading) }, library.problem) { list, problem ->
                if (problem == PlaceLibraryProblem.READ) SavedPlacesUi.ReadError else list
            }.distinctUntilChanged()
                .stateIn(viewModelScope, whileShown, SavedPlacesUi.Loading)

        val saveToggle: StateFlow<SaveToggleUi?> =
            combine(chosen, savedPlaces) { chosen, saved ->
                chosen?.let { place -> SaveToggleUi(place, saved.any { it.libraryKey() == place.libraryKey() }) }
            }.distinctUntilChanged()
                .stateIn(viewModelScope, whileShown, null)

        fun choose(
            place: Place,
            done: () -> Unit = {},
        ) = change {
            library.choose(place)
            done()
        }

        fun save(place: Place) = change { library.setSaved(place, true) }

        /** Removes [place]; [removed] gets its former position for [undoRemove]. */
        fun remove(
            place: Place,
            removed: (Int) -> Unit = {},
        ) = change {
            val index = savedPlaces.first().indexOfFirst { it.libraryKey() == place.libraryKey() }
            library.setSaved(place, false)
            if (index >= 0) removed(index)
        }

        /** Saves [place] again at [index], where it was before [remove], in one atomic change. */
        fun undoRemove(
            place: Place,
            index: Int,
        ) = change { library.restore(place, index) }

        /**
         * Moves [place] one step; true once the move is stored, false when it failed (the library reports why). The write
         * belongs to the view model, so leaving the screen does not cancel it halfway.
         */
        suspend fun move(
            place: Place,
            up: Boolean,
        ): Boolean =
            // Awaited here, so an unexpected failure is rethrown to the caller rather than lost in the Deferred.
            viewModelScope.async { attempt { library.move(place, up) } }.await()

        /** Clears the reported problem; a failed read is tried again. */
        fun dismissProblem() = library.dismissProblem()

        /** Runs a library write owned by the view model; a rolled-back write is reported by the library, other errors crash loudly. */
        private fun change(action: suspend () -> Unit) {
            viewModelScope.launch { attempt(action) }
        }

        private suspend fun attempt(action: suspend () -> Unit): Boolean =
            try {
                action()
                true
            } catch (_: PlaceWriteFailure) {
                false
            }
    }
