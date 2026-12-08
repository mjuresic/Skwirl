package com.mobile.skwirl.feature.weather.dashboard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.domain.network.NetworkMonitor
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

private const val STOP_TIMEOUT_MILLIS = 5_000L
private val DEFAULT_RATE_LIMIT_COOLDOWN: Duration = Duration.ofMinutes(1)
private val MAX_RATE_LIMIT_HOLD: Duration = Duration.ofDays(1)

/** [place] is `null` when there is nothing to show; the whole value is `null` while the default is being looked up. */
private data class Selection(
    val place: Place?,
)

/** A refresh outcome and the [selection] it was asked for, so that it is not reported for another one. */
private class Outcome(
    val selection: Selection,
    val message: WeatherMessage,
)

/** Per-place 429 hold windows `[from, until)`; a clock set back before `from` ends the hold instead of stretching it. */
private class RateLimitTracker {
    private data class Window(
        val from: Instant,
        val until: Instant,
    ) {
        fun isActive(now: Instant): Boolean = !now.isBefore(from) && now.isBefore(until)
    }

    private val holds = mutableMapOf<Place, Window>()

    fun isHeld(
        place: Place,
        now: Instant,
    ): Boolean = holds[place]?.isActive(now) == true

    fun record(
        place: Place,
        error: WeatherError?,
        now: Instant,
    ) {
        if (error !is WeatherError.RateLimited) return
        val wait = error.retryAfter?.coerceAtMost(MAX_RATE_LIMIT_HOLD) ?: DEFAULT_RATE_LIMIT_COOLDOWN
        if (wait.isZero || wait.isNegative) return
        holds[place] = Window(from = now, until = now.plus(wait))
    }

    fun clear(place: Place) {
        holds.remove(place)
    }
}

/**
 * State holder of the Weather home. Collect [uiState] with `collectAsStateWithLifecycle()`: the repository, connectivity
 * monitor and time-dependent re-evaluation stay active only while someone collects (plus five seconds for a
 * configuration change).
 *
 * When connectivity returns after being offline, stale or expired-coverage data (or a missing cache) is refreshed
 * automatically after [RECONNECT_DEBOUNCE_MILLIS] while respecting 429 rate-limit holds.
 *
 * The selected place survives process death through [SavedStateHandle].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WeatherDashboardViewModel
    @Inject
    @Suppress("LongParameterList") // Direct Hilt ViewModel dependencies.
    constructor(
        private val savedState: SavedStateHandle,
        private val repository: WeatherRepository,
        private val networkMonitor: NetworkMonitor,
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

        // Main-thread state for rate-limit holds and refresh-completion announcement deduplication.
        private val rateLimits = RateLimitTracker()
        private var lastAnnouncedSelection: Selection? = null
        private var lastAnnouncedRetrievedAt: Instant? = null

        /** The place [uiState] was last built for, to tell a change of place from a new collection. */
        private var renderedPlace: Place? = null

        val uiState: StateFlow<WeatherUiState> =
            selection
                .flatMapLatest { selected ->
                    when {
                        selected == null -> flowOf(WeatherUiState.Loading(place = null))
                        selected.place == null -> flowOf(WeatherUiState.NoPlace)
                        else -> dashboard(selected)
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
         * Outcomes of refreshes, each delivered to one collector at most once, and not at all if another place was
         * selected in the meantime. Collect inside `repeatOnLifecycle(Lifecycle.State.STARTED)` so none is consumed while
         * the screen is not visible. The banner already announces failures (SCREENS.md §1.4), so do not announce those
         * twice.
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
            val place = selected.place ?: return
            startRefresh(selected, place, automatic = false)
        }

        /** The action of the error state and the banner; the same request as [refresh]. */
        fun retry() = refresh()

        private fun startRefresh(
            selected: Selection,
            place: Place,
            automatic: Boolean,
        ) {
            if (refreshJob?.isActive == true) return
            refreshJob =
                viewModelScope.launch {
                    val running = RefreshAttempt(place, isRunning = true)
                    attempt.value = running
                    var recordedFailure: WeatherError? = null
                    try {
                        val result = if (automatic) repository.refreshAutomatically(place) else repository.refresh(place)
                        recordedFailure = handleRefreshResult(selected, place, result, automatic)
                    } finally {
                        // Also on cancellation, so the screen is never left refreshing.
                        attempt.compareAndSet(running, RefreshAttempt(place, false, recordedFailure, clock.instant()))
                    }
                }
        }

        private fun handleRefreshResult(
            selected: Selection,
            place: Place,
            result: DomainResult<Forecast, WeatherError>,
            automatic: Boolean,
        ): WeatherError? =
            when (result) {
                is DomainResult.Success -> {
                    rateLimits.clear(place)
                    emitForecastUpdatedOnce(selected, result.value.retrievedAt)
                    null
                }

                is DomainResult.Failure -> {
                    val error = result.error
                    rateLimits.record(place, error, clock.instant())
                    if (automatic && error is WeatherError.RateLimited) {
                        // Quietly honour the hold without replacing a stale banner with a refresh-failed error.
                        null
                    } else {
                        outcomes.trySend(Outcome(selected, WeatherMessage.RefreshFailed(error)))
                        error
                    }
                }
            }

        private fun dashboard(selected: Selection): Flow<WeatherUiState> =
            channelFlow {
                val place = checkNotNull(selected.place)
                if (renderedPlace != place) {
                    renderedPlace = place
                    send(WeatherUiState.Loading(place.toUi()))
                }

                val latestSnapshot = MutableStateFlow<ForecastSnapshot?>(null)
                val supersededOffline = MutableStateFlow<ForecastSnapshot?>(null)
                val connectivity =
                    observeReconnects(
                        scope = this,
                        onReconnect = {
                            latestSnapshot.value?.takeIf { it.lastError?.isOffline == true }?.let { supersededOffline.value = it }
                            clearOfflineAttempt(place)
                        },
                        onDebouncedReconnect = { maybeAutoRefreshOnReconnect(selected, latestSnapshot.value) },
                    )

                var refreshBaseline: Instant? = null
                val snapshots =
                    repository.observeForecast(place).onEach { snapshot ->
                        latestSnapshot.value = snapshot
                        if (snapshot !== supersededOffline.value) supersededOffline.value = null
                        if (snapshot.lastError is WeatherError.RateLimited) {
                            viewModelScope.launch { rateLimits.record(place, snapshot.lastError, clock.instant()) }
                        }
                        refreshBaseline =
                            advanceBackgroundRefresh(refreshBaseline, snapshot) { updatedAt ->
                                viewModelScope.launch {
                                    if (selection.value === selected && attempt.value?.isRunning != true) {
                                        emitForecastUpdatedOnce(selected, updatedAt)
                                    }
                                }
                            }
                    }

                combine(
                    snapshots.repeatedAsTimePasses(clock),
                    attempt,
                    connectivity,
                    supersededOffline,
                ) { snapshot, latestAttempt, online, superseded ->
                    val effective = effectiveSnapshot(snapshot, online, superseded)
                    reducer.reduce(effective, latestAttempt, clock.instant(), localeProvider.locale(), online)
                }.collect { send(it) }
            }

        private fun observeReconnects(
            scope: CoroutineScope,
            onReconnect: () -> Unit,
            onDebouncedReconnect: () -> Unit,
        ): Flow<Boolean> {
            var sawOffline = false
            var debounceJob: Job? = null
            return networkMonitor.isOnline.distinctUntilChanged().onEach { isOnline ->
                if (!isOnline) {
                    sawOffline = true
                    debounceJob?.cancel()
                    debounceJob = null
                } else if (sawOffline) {
                    sawOffline = false
                    onReconnect()
                    debounceJob?.cancel()
                    debounceJob =
                        scope.launch {
                            delay(RECONNECT_DEBOUNCE_MILLIS)
                            onDebouncedReconnect()
                        }
                }
            }
        }

        private fun clearOfflineAttempt(place: Place) {
            viewModelScope.launch {
                val current = attempt.value ?: return@launch
                if (current.isSettledOfflineFor(place)) {
                    attempt.compareAndSet(current, null)
                }
            }
        }

        private fun maybeAutoRefreshOnReconnect(
            selected: Selection,
            snapshot: ForecastSnapshot?,
        ) {
            viewModelScope.launch {
                val place = selected.place ?: return@launch
                val busy = selection.value !== selected || refreshJob?.isActive == true || snapshot?.isRefreshing == true
                val now = clock.instant()
                if (busy || rateLimits.isHeld(place, now)) return@launch
                if (snapshot.needsReconnectRefresh(now)) {
                    startRefresh(selected, place, automatic = true)
                }
            }
        }

        private fun emitForecastUpdatedOnce(
            selected: Selection,
            retrievedAt: Instant,
        ) {
            if (lastAnnouncedSelection === selected && lastAnnouncedRetrievedAt == retrievedAt) return
            lastAnnouncedSelection = selected
            lastAnnouncedRetrievedAt = retrievedAt
            outcomes.trySend(Outcome(selected, WeatherMessage.ForecastUpdated))
        }

        companion object {
            /** Delay after connectivity returns before starting an automatic refresh, preventing storms on flapping links. */
            const val RECONNECT_DEBOUNCE_MILLIS: Long = 1_500L
        }
    }

private fun RefreshAttempt.isSettledOfflineFor(place: Place): Boolean = this.place == place && !isRunning && failure?.isOffline == true

private fun ForecastSnapshot?.needsReconnectRefresh(now: Instant): Boolean {
    val forecast = this?.forecast ?: return true
    val moment = ForecastMoment(forecast, now)
    return moment.isStale || moment.freshness.isBeyondCoverage
}

private fun effectiveSnapshot(
    snapshot: ForecastSnapshot,
    isOnline: Boolean,
    supersededOffline: ForecastSnapshot?,
): ForecastSnapshot =
    if (isOnline && snapshot === supersededOffline && snapshot.lastError?.isOffline == true) {
        snapshot.copy(lastError = null)
    } else {
        snapshot
    }

private fun advanceBackgroundRefresh(
    baselineRetrievedAt: Instant?,
    snapshot: ForecastSnapshot,
    onCompleted: (Instant) -> Unit,
): Instant? =
    when {
        snapshot.isRefreshing -> {
            baselineRetrievedAt ?: snapshot.forecast?.retrievedAt
        }

        baselineRetrievedAt != null -> {
            val updatedAt = snapshot.forecast?.retrievedAt
            if (snapshot.lastError == null && updatedAt != null && updatedAt.isAfter(baselineRetrievedAt)) {
                onCompleted(updatedAt)
            }
            null
        }

        else -> {
            null
        }
    }
