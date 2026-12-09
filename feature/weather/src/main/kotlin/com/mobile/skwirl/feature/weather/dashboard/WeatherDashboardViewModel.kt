package com.mobile.skwirl.feature.weather.dashboard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.domain.network.NetworkMonitor
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.ForecastStorage
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherRepository
import com.mobile.skwirl.feature.weather.diagnostics.DashboardLoadTrace
import com.mobile.skwirl.feature.weather.diagnostics.NoOpWeatherTraces
import com.mobile.skwirl.feature.weather.diagnostics.WeatherTraces
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingCommand
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext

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

/** Marks that [selection] at [clearCount] has already settled its initial dashboard load trace. */
private class SettledLoad(
    val selection: Selection,
    val clearCount: Long,
)

/** A deferred automatic reconnect refresh tied to the connectivity [generation] whose debounce armed it. */
private data class PendingReconnect(
    val selection: Selection,
    val generation: Long,
) {
    fun isSuperseded(
        selected: Selection,
        generation: Long,
    ): Boolean = selection === selected && this.generation < generation
}

/**
 * State holder of the Weather home. Collect [uiState] with `collectAsStateWithLifecycle()`: the repository, connectivity
 * monitor and time-dependent re-evaluation stay active only while someone collects (plus five seconds for a
 * configuration change).
 *
 * When connectivity returns after being offline, stale or expired-coverage data (or a missing cache) is refreshed
 * automatically after [RECONNECT_DEBOUNCE_MILLIS] while respecting 429 rate-limit holds.
 *
 * When the user clears the stored forecasts, the retained state is dropped at once, so a cleared forecast is never
 * shown again; the place is fetched anew when the screen is next collected.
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
        private val storage: ForecastStorage,
        private val networkMonitor: NetworkMonitor,
        private val clock: Clock,
        private val localeProvider: LocaleProvider,
        defaultPlaceProvider: DefaultPlaceProvider,
        @PresentationDispatcher presentationDispatcher: CoroutineDispatcher,
        private val traces: WeatherTraces = NoOpWeatherTraces,
    ) : ViewModel() {
        private val persistedSelection = defaultPlaceProvider.selections
        private val selection =
            MutableStateFlow(
                if (persistedSelection == null) savedState.savedPlace()?.let(::Selection) else null,
            )
        private val attempt = MutableStateFlow<RefreshAttempt?>(null)
        private val activeSnapshot = MutableStateFlow<ForecastSnapshot?>(null)
        private val activeOnline = MutableStateFlow(true)
        private val connectivityGeneration = AtomicLong(0L)

        /** The dispatcher of [viewModelScope] (main); connectivity bookkeeping and refresh decisions both run on it. */
        private val mainDispatcher: CoroutineContext
            get() = checkNotNull(viewModelScope.coroutineContext[ContinuationInterceptor])
        private var refreshJob: Job? = null
        private val reducer = DashboardStateReducer()

        // Main-thread state for deferred reconnect refresh and refresh-completion announcement deduplication.
        private var pendingReconnect: PendingReconnect? = null
        private var lastAnnouncedSelection: Selection? = null
        private var lastAnnouncedRetrievedAt: Instant? = null

        /**
         * The place [uiState] was last built for and the clear count then, to tell a change of place or cleared storage
         * from a new collection.
         */
        private var rendered: Pair<Place, Long>? = null

        @Volatile
        private var settledLoad: SettledLoad? = null

        // Only the latest matters: an outcome nobody saw is not replayed after newer ones.
        private val outcomes = Channel<Outcome>(capacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

        /** Drops what refers to the forecast shown so far, when the place changes or storage is cleared. Main thread. */
        private val forgetShownForecast: () -> Unit = {
            pendingReconnect = null
            activeSnapshot.value = null
            settledLoad = null
            refreshJob?.cancel()
            refreshJob = null
            attempt.value = null
        }

        private val dashboardState = MutableStateFlow(loadingState(selection.value))
        val uiState: StateFlow<WeatherUiState> = dashboardState.asStateFlow()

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
            val updates =
                selection
                    .flatMapLatest { selected ->
                        if (selected?.place != null) dashboard(selected) else flowOf(loadingState(selected))
                    }.flowOn(presentationDispatcher)
            val sharing =
                whileSubscribedUntilCleared(storage.clears) {
                    forgetShownForecast()
                    outcomes.tryReceive()
                }
            viewModelScope.launch {
                sharing.command(dashboardState.subscriptionCount).collectLatest { command ->
                    when (command) {
                        SharingCommand.START -> updates.collect { dashboardState.value = it }
                        SharingCommand.STOP -> Unit
                        SharingCommand.STOP_AND_RESET_REPLAY_CACHE -> dashboardState.value = loadingState(selection.value)
                    }
                }
            }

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
            forgetShownForecast()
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

        @Suppress("TooGenericExceptionCaught")
        private fun startRefresh(
            selected: Selection,
            place: Place,
            automatic: Boolean,
        ) {
            if (refreshJob?.isActive == true) return
            refreshJob =
                viewModelScope.launch {
                    val job = coroutineContext[Job]
                    val running = RefreshAttempt(place, isRunning = true)
                    val hadCachedForecast = activeSnapshot.value?.forecast != null
                    val trace = traces.startDashboardLoad()
                    attempt.value = running
                    var recordedFailure: WeatherError? = null
                    var succeeded = false
                    try {
                        val result = if (automatic) repository.refreshAutomatically(place) else repository.refresh(place)
                        coroutineContext.ensureActive()
                        when (result) {
                            is DomainResult.Success -> {
                                trace.onSuccess(fromCache = false)
                                succeeded = true
                            }

                            is DomainResult.Failure -> {
                                trace.onFailure(result.error, hadCachedForecast = hadCachedForecast)
                            }
                        }
                        recordedFailure = handleRefreshResult(selected, result, automatic)
                    } catch (cancellation: CancellationException) {
                        trace.onCancelled()
                        throw cancellation
                    } catch (unexpected: Throwable) {
                        trace.onFailure(WeatherError.Unknown(), hadCachedForecast = hadCachedForecast)
                        throw unexpected
                    } finally {
                        trace.stop()
                        // Also on cancellation, so the screen is never left refreshing.
                        attempt.compareAndSet(running, RefreshAttempt(place, false, recordedFailure, clock.instant()))
                        if (refreshJob === job) refreshJob = null
                        if (succeeded) {
                            if (pendingReconnect?.selection === selected) pendingReconnect = null
                        } else if (isActive) {
                            consumePendingReconnectIfIdle(selected)
                        }
                    }
                }
        }

        private fun handleRefreshResult(
            selected: Selection,
            result: DomainResult<Forecast, WeatherError>,
            automatic: Boolean,
        ): WeatherError? =
            when (result) {
                is DomainResult.Success -> {
                    emitForecastUpdatedOnce(selected, result.value.retrievedAt)
                    null
                }

                is DomainResult.Failure -> {
                    val error = result.error
                    if (automatic && error is WeatherError.RateLimited) {
                        // Quietly honour the repository's 429 hold without replacing a stale banner with a refresh-failed error.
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
                val clearsAtStart = storage.clears.value
                val building = place to clearsAtStart
                if (rendered != building) {
                    rendered = building
                    send(WeatherUiState.Loading(place.toUi()))
                }
                val alreadySettled = settledLoad?.let { it.selection === selected && it.clearCount == clearsAtStart } == true
                val activeLoad =
                    ActiveDashboardLoad(if (alreadySettled) null else traces.startDashboardLoad()) {
                        settledLoad = SettledLoad(selected, clearsAtStart)
                    }

                activeLoad.execute {
                    val latestSnapshot = MutableStateFlow<ForecastSnapshot?>(null)
                    val supersededOffline = MutableStateFlow<ForecastSnapshot?>(null)
                    val connectivity =
                        observeReconnects(this, selected) {
                            latestSnapshot.value?.takeIf { it.lastError?.isOffline == true }?.let { supersededOffline.value = it }
                            clearOfflineAttempt(place)
                        }
                    var refreshBaseline: Instant? = null
                    val snapshots =
                        repository.observeForecast(place).onEach { snapshot ->
                            activeLoad.onSnapshot(snapshot)
                            latestSnapshot.value = snapshot
                            activeSnapshot.value = snapshot
                            if (snapshot !== supersededOffline.value) supersededOffline.value = null
                            if (!snapshot.isRefreshing) viewModelScope.launch { consumePendingReconnectIfIdle(selected) }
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
                        localeProvider.changes,
                    ) { snapshot, latest, online, superseded, locale ->
                        reducer.reduce(
                            effectiveSnapshot(snapshot, online, superseded),
                            latest,
                            clock.instant(),
                            locale,
                            online,
                        )
                    }.collect { state ->
                        activeLoad.onState(state)
                        send(state)
                    }
                }
            }

        private fun observeReconnects(
            scope: CoroutineScope,
            selected: Selection,
            onReconnect: () -> Unit,
        ): Flow<Boolean> {
            var sawOffline = false
            var debounceJob: Job? = null
            return networkMonitor.isOnline.distinctUntilChanged().onEach { isOnline ->
                // Advance the generation on the main thread, the same thread that decides to launch an automatic
                // refresh, so no connectivity change can slip between that decision and startRefresh.
                val generation =
                    withContext(mainDispatcher) {
                        val next = connectivityGeneration.incrementAndGet()
                        activeOnline.value = isOnline
                        if (!isOnline && pendingReconnect?.isSuperseded(selected, next) == true) pendingReconnect = null
                        next
                    }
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
                            viewModelScope.launch {
                                if (selection.value === selected && activeOnline.value && connectivityGeneration.get() == generation) {
                                    pendingReconnect = PendingReconnect(selected, generation)
                                    consumePendingReconnectIfIdle(selected)
                                }
                            }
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

        private fun consumePendingReconnectIfIdle(selected: Selection) {
            val pending = pendingReconnect?.takeIf { it.selection === selected && selection.value === selected } ?: return
            if (!activeOnline.value || pending.generation != connectivityGeneration.get()) {
                pendingReconnect = null
                return
            }
            val snapshot = activeSnapshot.value
            val place = selected.place
            if (refreshJob?.isActive != true && snapshot?.isRefreshing != true) {
                pendingReconnect = null
                if (place != null && snapshot.needsReconnectRefresh(clock.instant())) {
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

private fun loadingState(selected: Selection?): WeatherUiState =
    when (selected) {
        null -> WeatherUiState.Loading(place = null)
        else -> selected.place?.let { WeatherUiState.Loading(it.toUi()) } ?: WeatherUiState.NoPlace
    }

/**
 * [SharingStarted.WhileSubscribed], except that a change of [clears] calls [onCleared], resets the retained state to its
 * loading state for the selected place and stops the upstream. A collector, now or later, starts it again.
 */
@OptIn(ExperimentalCoroutinesApi::class)
private fun whileSubscribedUntilCleared(
    clears: StateFlow<Long>,
    onCleared: () -> Unit,
): SharingStarted {
    val shown = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS)
    val clearsBefore = clears.value
    return SharingStarted { subscriptions ->
        clears.flatMapLatest { count ->
            flow {
                if (count != clearsBefore) {
                    onCleared()
                    emit(SharingCommand.STOP_AND_RESET_REPLAY_CACHE)
                }
                emitAll(shown.command(subscriptions))
            }
        }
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

private class ActiveDashboardLoad(
    private val trace: DashboardLoadTrace?,
    private val onSettled: () -> Unit,
) {
    private var open = trace != null
    private var firstSnapshotSeen = false
    private var firstSnapshotHadForecast = false

    @Suppress("TooGenericExceptionCaught")
    inline fun execute(block: () -> Unit) {
        try {
            block()
        } catch (cancellation: CancellationException) {
            closeIfOpen()
            throw cancellation
        } catch (unexpected: Throwable) {
            onFailure(WeatherError.Unknown())
            throw unexpected
        } finally {
            closeIfOpen()
        }
    }

    fun onSnapshot(snapshot: ForecastSnapshot) {
        if (!firstSnapshotSeen) {
            firstSnapshotSeen = true
            firstSnapshotHadForecast = snapshot.forecast != null
        }
    }

    fun onState(state: WeatherUiState) {
        if (!open) return
        when (state) {
            is WeatherUiState.Content -> {
                open = false
                trace?.onSuccess(fromCache = firstSnapshotHadForecast)
                trace?.stop()
                onSettled()
            }

            is WeatherUiState.Error -> {
                open = false
                trace?.onFailure(error = state.error, hadCachedForecast = false)
                trace?.stop()
                onSettled()
            }

            is WeatherUiState.Loading,
            WeatherUiState.NoPlace,
            -> {}
        }
    }

    fun onFailure(error: WeatherError) {
        if (!open) return
        open = false
        trace?.onFailure(error = error, hadCachedForecast = false)
        trace?.stop()
    }

    fun closeIfOpen() {
        if (!open) return
        open = false
        trace?.onCancelled()
        trace?.stop()
    }
}
