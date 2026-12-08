package com.mobile.skwirl.feature.weather.dashboard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** [place] is `null` when there is nothing to show; the whole value is `null` while the default is being looked up. */
private data class Selection(
    val place: Place?,
)

/** A refresh outcome and the [selection] it was asked for, so that it is not reported for another one. */
private class Outcome(
    val selection: Selection,
    val message: WeatherMessage,
)

/**
 * State holder of the Weather home. Collect [uiState] with `collectAsStateWithLifecycle()`: the repository is observed,
 * and time-dependent values are re-evaluated, only while someone collects (plus five seconds for a configuration
 * change).
 *
 * The selected place survives process death through [SavedStateHandle].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WeatherDashboardViewModel
    @Inject
    constructor(
        private val savedState: SavedStateHandle,
        private val repository: WeatherRepository,
        private val clock: Clock,
        private val localeProvider: LocaleProvider,
        defaultPlaceProvider: DefaultPlaceProvider,
        @PresentationDispatcher presentationDispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val persistedSelection = defaultPlaceProvider.selections
        private val selection =
            MutableStateFlow(
                if (persistedSelection == null) savedState.savedPlace()?.let(::Selection) else null,
            )
        private val attempt = MutableStateFlow<RefreshAttempt?>(null)
        private var refreshJob: Job? = null
        private val reducer = DashboardStateReducer()

        /** The place [uiState] was last built for, to tell a change of place from a new collection. */
        private var renderedPlace: Place? = null

        val uiState: StateFlow<WeatherUiState> =
            selection
                .flatMapLatest { selected ->
                    when {
                        selected == null -> flowOf(WeatherUiState.Loading(place = null))
                        selected.place == null -> flowOf(WeatherUiState.NoPlace)
                        else -> dashboard(selected.place)
                    }
                }.flowOn(presentationDispatcher)
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = WeatherUiState.Loading(selection.value?.place?.toUi()),
                )

        // Only the latest matters: an outcome nobody saw is not replayed after newer ones.
        private val outcomes = Channel<Outcome>(capacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

        /**
         * Outcomes of [refresh] and [retry], each delivered to one collector at most once, and not at all if another
         * place was selected in the meantime. Collect inside
         * `repeatOnLifecycle(Lifecycle.State.STARTED)` so none is consumed while the screen is not visible. The banner
         * already announces failures (SCREENS.md §1.4), so do not announce those twice.
         */
        val messages: Flow<WeatherMessage> =
            outcomes
                .receiveAsFlow()
                // By identity: coming back to the same place later is a new selection.
                .filter { it.selection === selection.value }
                .map { it.message }

        init {
            val stored = persistedSelection
            if (stored != null) {
                viewModelScope.launch {
                    stored.collect { place ->
                        if (place != null) selectPlace(place) else selection.compareAndSet(null, Selection(null))
                    }
                }
            } else if (selection.value == null) {
                viewModelScope.launch {
                    val default = defaultPlaceProvider.defaultPlace()
                    // A place selected meanwhile wins.
                    selection.compareAndSet(null, Selection(default))
                }
            }
        }

        /** Shows [place] and remembers it for this screen. */
        fun selectPlace(place: Place) {
            // Saved even if already shown: choosing the default explicitly must outlive a change of default.
            savedState.savePlace(place)
            if (selection.value?.place == place) return
            refreshJob?.cancel()
            refreshJob = null
            attempt.value = null
            selection.value = Selection(place)
        }

        /** Fetches the selected place again. Does nothing while a refresh asked for here is running. */
        fun refresh() {
            val selected = selection.value ?: return
            val place = selected.place
            if (place == null || refreshJob?.isActive == true) return
            refreshJob =
                viewModelScope.launch {
                    val running = RefreshAttempt(place, isRunning = true)
                    attempt.value = running
                    var failure: WeatherError? = null
                    try {
                        failure = repository.refresh(place).errorOrNull()
                        val message = failure?.let(WeatherMessage::RefreshFailed) ?: WeatherMessage.ForecastUpdated
                        outcomes.trySend(Outcome(selected, message))
                    } finally {
                        // Also on cancellation, so the screen is never left refreshing.
                        attempt.compareAndSet(running, RefreshAttempt(place, false, failure, clock.instant()))
                    }
                }
        }

        /** The action of the error state and the banner; the same request as [refresh]. */
        fun retry() = refresh()

        private fun dashboard(place: Place): Flow<WeatherUiState> =
            combine(repository.observeForecast(place).repeatedAsTimePasses(clock), attempt) { snapshot, latestAttempt ->
                reducer.reduce(snapshot, latestAttempt, clock.instant(), localeProvider.locale())
            }.onStart {
                // Replace the previous place at once; on a new collection of the same one, keep what is on screen.
                if (renderedPlace != place) {
                    renderedPlace = place
                    emit(WeatherUiState.Loading(place.toUi()))
                }
            }
    }
