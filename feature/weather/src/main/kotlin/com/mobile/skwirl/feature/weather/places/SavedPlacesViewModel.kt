package com.mobile.skwirl.feature.weather.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.PlaceLibraryProblem
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import com.mobile.skwirl.core.domain.place.SavedForecastReader
import com.mobile.skwirl.core.domain.place.libraryKey
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.feature.weather.dashboard.LocaleProvider
import com.mobile.skwirl.feature.weather.dashboard.PresentationDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

private const val MINUTE_MS = 60_000L
private const val STOP_TIMEOUT_MS = 5_000L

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
 * that row's place only. Reads the cache only; it never schedules a provider request.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SavedPlacesViewModel
    @Inject
    constructor(
        private val library: PlaceLibrary,
        private val forecasts: SavedForecastReader,
        private val clock: Clock,
        private val locale: LocaleProvider,
        @PresentationDispatcher private val dispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        val problem: StateFlow<PlaceLibraryProblem?> = library.problem

        val selected: StateFlow<Place?> =
            library.selected.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

        private val content: Flow<SavedPlacesUi> =
            combine(library.saved, library.selected, ::Pair)
                .flatMapLatest { (places, chosen) ->
                    val cached: Flow<List<Forecast?>> =
                        if (places.isEmpty()) {
                            flowOf(emptyList())
                        } else {
                            // Waits for every row's cache read, so no row says "No forecast saved" before it is known.
                            combine(places.map(forecasts::observe)) { it.toList() }
                        }
                    combine(cached, minuteTicks(clock)) { list, now ->
                        SavedPlacesUi.Content(savedRows(places, chosen, list, now, locale.locale()))
                    }
                }.flowOn(dispatcher)

        val state: StateFlow<SavedPlacesUi> =
            combine(content.onStart { emit(SavedPlacesUi.Loading) }, library.problem) { list, problem ->
                if (problem == PlaceLibraryProblem.READ && list !is SavedPlacesUi.Content) SavedPlacesUi.ReadError else list
            }.distinctUntilChanged()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SavedPlacesUi.Loading)

        val saveToggle: StateFlow<SaveToggleUi?> =
            combine(library.selected, library.saved) { chosen, saved ->
                chosen?.let { place -> SaveToggleUi(place, saved.any { it.libraryKey() == place.libraryKey() }) }
            }.distinctUntilChanged()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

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
            val index = library.saved.first().indexOfFirst { it.libraryKey() == place.libraryKey() }
            library.setSaved(place, false)
            if (index >= 0) removed(index)
        }

        /** Saves [place] again at [index], where it was before [remove]. */
        fun undoRemove(
            place: Place,
            index: Int,
        ) = change {
            library.setSaved(place, true)
            val now = library.saved.first().indexOfFirst { it.libraryKey() == place.libraryKey() }
            repeat((now - index).coerceAtLeast(0)) { library.move(place, up = true) }
        }

        fun move(
            place: Place,
            up: Boolean,
        ) = change { library.move(place, up) }

        /** Clears the reported problem; a failed read is tried again. */
        fun dismissProblem() = library.dismissProblem()

        private fun change(action: suspend () -> Unit) =
            viewModelScope.launch {
                try {
                    action()
                } catch (_: PlaceWriteFailure) {
                    // The library reports the problem; the active screen shows it.
                }
            }
    }
