package com.mobile.skwirl.feature.weather.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.domain.network.NetworkMonitor
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.dashboard.PresentationDispatcher
import com.mobile.skwirl.feature.weather.diagnostics.CitySearchTrace
import com.mobile.skwirl.feature.weather.diagnostics.NoOpWeatherTraces
import com.mobile.skwirl.feature.weather.diagnostics.WeatherTraces
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingCommand
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.Normalizer
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

internal const val SEARCH_QUERY_KEY = "weather.search.query"
private const val STOP_TIMEOUT_MILLIS = 5_000L

internal data class SearchRequest(
    val normalizedQuery: String,
    val generation: Long,
    val debounced: Boolean,
    /** Rows visible when this request was accepted; immutable, so no response can leak into a later request. */
    val previousResults: List<PlaceSearchItemUi> = emptyList(),
    /** `true` when the user tapped Retry explicitly, allowing a network attempt even if the monitor reports offline. */
    val explicitRetry: Boolean = false,
) {
    val isSearchable: Boolean
        get() = normalizedQuery.isSearchable()
}

internal sealed interface SearchPhase {
    val generation: Long

    data class Idle(
        override val generation: Long,
    ) : SearchPhase

    data class Loading(
        override val generation: Long,
        val query: String,
        val previousResults: List<PlaceSearchItemUi>,
    ) : SearchPhase

    data class Results(
        override val generation: Long,
        val query: String,
        val items: List<PlaceSearchItemUi>,
    ) : SearchPhase

    data class Empty(
        override val generation: Long,
        val query: String,
    ) : SearchPhase

    data class Offline(
        override val generation: Long,
        val query: String,
        val error: WeatherError.Network,
    ) : SearchPhase

    data class Error(
        override val generation: Long,
        val query: String,
        val error: WeatherError,
    ) : SearchPhase
}

private data class SearchContext(
    val recent: List<PlaceSearchItemUi>,
    val saved: List<PlaceSearchItemUi>,
    val isOffline: Boolean,
)

private data class PipelineSnapshot(
    val query: String,
    val generation: Long,
    val phase: SearchPhase,
    val state: PlaceSearchUiState,
)

/**
 * State holder for city search (SPEC §5.2, docs/design/SCREENS.md §2).
 *
 * Collect [uiState] with `collectAsStateWithLifecycle()`: recent searches and active requests stay alive only while
 * collected (plus five seconds for a configuration change), while query edits keep [uiState] synchronously current even
 * if collection is paused. After that, recent and saved places are forgotten, so rows removed meanwhile (for example
 * cleared in Settings) are never shown again. The current query survives process death via [SavedStateHandle].
 *
 * Search results are never selected automatically; call [select] on explicit user action to emit
 * [PlaceSearchEvent.PlaceSelected] via [events].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlaceSearchViewModel
    @Inject
    @Suppress("LongParameterList")
    constructor(
        private val savedState: SavedStateHandle,
        private val repository: PlaceSearchRepository,
        private val recentSearches: RecentSearches,
        private val networkMonitor: NetworkMonitor,
        private val languageProvider: SearchLanguageProvider,
        @PresentationDispatcher private val presentationDispatcher: CoroutineDispatcher,
        private val traces: WeatherTraces = NoOpWeatherTraces,
    ) : ViewModel() {
        private val initialQuery: String = savedState.get<String>(SEARCH_QUERY_KEY).orEmpty()
        private val generationCounter = AtomicLong(0L)
        private val rawQuery = MutableStateFlow(initialQuery)
        private val online = MutableStateFlow(true)

        /** Results are ranked near the shown place, else the last one chosen. Never asks for a location. */
        private val shownPlace = MutableStateFlow<Coordinates?>(null)
        private val lastChosenPlace = MutableStateFlow<Coordinates?>(null)

        private val requests =
            MutableStateFlow(
                SearchRequest(
                    normalizedQuery = normalizeQuery(initialQuery),
                    generation = 0L,
                    debounced = false,
                ),
            )

        @Volatile
        private var publishedPhase: SearchPhase = SearchPhase.Idle(generation = 0L)

        private val _uiState = MutableStateFlow(initialUiState(initialQuery))

        /** Synchronous query stream for text fields that should not wait on a background hop. */
        val query: StateFlow<String> = rawQuery.asStateFlow()

        val uiState: StateFlow<PlaceSearchUiState> = _uiState.asStateFlow()

        private val libraryWrites = Mutex()
        private var selectionVersion = 0L

        private val selectionEvents = Channel<PlaceSearchEvent>(capacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

        /**
         * One-off events delivered to a single collector at most once. Collect inside
         * `repeatOnLifecycle(Lifecycle.State.STARTED)` so selections are never consumed while hidden.
         */
        val events: Flow<PlaceSearchEvent> = selectionEvents.receiveAsFlow()

        init {
            // Collected and published on Main, the same thread as user edits, so a stale snapshot can never be written
            // after a newer edit; the search work itself runs on the presentation dispatcher (flowOn below).
            viewModelScope.launch {
                SharingStarted
                    .WhileSubscribed(STOP_TIMEOUT_MILLIS)
                    .command(_uiState.subscriptionCount)
                    .distinctUntilChanged()
                    .collectLatest { command ->
                        if (command == SharingCommand.START) {
                            observeActiveSearch()
                        } else {
                            // Read again on the next collection.
                            _uiState.update { it.withoutLibraryRows() }
                        }
                    }
            }
        }

        /** Updates the search field text, persists it in [SavedStateHandle], and schedules or cancels search. */
        fun onQueryChanged(query: String) {
            savedState[SEARCH_QUERY_KEY] = query
            rawQuery.value = query
            val normalized = normalizeQuery(query)
            val current = requests.value
            val normalizedIsSearchable = normalized.isSearchable()
            if (!current.isSearchable && !normalizedIsSearchable) {
                _uiState.update { it.copy(query = query, content = idleOrRecent(it.recentSearches)) }
                return
            }
            if (current.isSearchable && current.normalizedQuery == normalized) {
                _uiState.update { it.copy(query = query) }
                return
            }
            val currentState = _uiState.value
            val previousResults = if (normalizedIsSearchable) previousResultsFrom(currentState.content) else emptyList()
            requests.value =
                SearchRequest(
                    normalizedQuery = normalized,
                    generation = generationCounter.incrementAndGet(),
                    debounced = normalizedIsSearchable,
                    previousResults = previousResults,
                )
            _uiState.value =
                if (!normalizedIsSearchable) {
                    currentState.copy(query = query, content = idleOrRecent(currentState.recentSearches))
                } else {
                    currentState.copy(
                        query = query,
                        content = PlaceSearchContent.Loading(query = normalized, previousResults = previousResults),
                    )
                }
        }

        /** Clears the search field and cancels any pending or in-flight search immediately. */
        fun clearQuery() {
            onQueryChanged("")
        }

        /**
         * Re-runs the current searchable query immediately when its published phase is [PlaceSearchContent.Error] or
         * [PlaceSearchContent.Offline]. Bumps generation synchronously so repeated taps are ignored as already loading.
         */
        fun retry() {
            val current = requests.value
            val phase = publishedPhase
            val canRetry =
                current.isSearchable &&
                    phase.generation == current.generation &&
                    (phase is SearchPhase.Error || phase is SearchPhase.Offline)
            if (!canRetry) return
            requests.value =
                SearchRequest(
                    normalizedQuery = current.normalizedQuery,
                    generation = generationCounter.incrementAndGet(),
                    debounced = false,
                    explicitRetry = true,
                )
        }

        /** Records [place] in recent searches and emits [PlaceSearchEvent.PlaceSelected] on [events]. */
        val libraryProblem = recentSearches.problem

        fun dismissLibraryProblem() = recentSearches.dismissProblem()

        fun select(place: Place) {
            val version = ++selectionVersion
            viewModelScope.launch {
                try {
                    libraryWrites.withLock { recentSearches.record(place) }
                } catch (_: PlaceWriteFailure) {
                    return@launch // The library publishes the error and search stays open.
                }
                if (version == selectionVersion) selectionEvents.trySend(PlaceSearchEvent.PlaceSelected(place))
            }
        }

        /** Clears all recorded recent searches. */
        fun clearRecentSearches() {
            viewModelScope.launch {
                try {
                    libraryWrites.withLock { recentSearches.clear() }
                } catch (_: PlaceWriteFailure) {
                    // The library publishes the error; the transaction retained the previous history.
                }
            }
        }

        private suspend fun observeActiveSearch() =
            coroutineScope {
                var sawOffline = false
                var reconnectRetryJob: Job? = null
                launch {
                    networkMonitor.isOnline.distinctUntilChanged().collect { isOnline ->
                        online.value = isOnline
                        if (!isOnline) {
                            sawOffline = true
                            reconnectRetryJob?.cancel()
                            reconnectRetryJob = null
                        } else if (sawOffline) {
                            sawOffline = false
                            reconnectRetryJob?.cancel()
                            reconnectRetryJob =
                                launch {
                                    delay(RECONNECT_DEBOUNCE_MILLIS)
                                    if (online.value) retryOfflineAfterReconnect()
                                }
                        }
                    }
                }
                launch { recentSearches.selectedPlace.collect { shownPlace.value = it?.coordinates } }
                val searchContext =
                    combine(
                        // One subscription to recent places, which also gives the reference point.
                        recentSearches.recentPlaces
                            .onEach { lastChosenPlace.value = it.firstOrNull()?.coordinates }
                            .map { it.toSearchItems() },
                        recentSearches.savedPlaces.map { it.toSearchItems() },
                        online,
                    ) { recentItems, savedItems, isOnline ->
                        SearchContext(recent = recentItems, saved = savedItems, isOffline = !isOnline)
                    }
                combine(
                    rawQuery,
                    requests,
                    searchPhaseFlow(),
                    searchContext,
                ) { currentQuery, currentRequest, phase, context ->
                    PipelineSnapshot(
                        query = currentQuery,
                        generation = currentRequest.generation,
                        phase = phase,
                        state =
                            reduceSearchState(currentQuery, currentRequest, phase, context.recent)
                                .copy(savedPlaces = context.saved, isOffline = context.isOffline),
                    )
                }.flowOn(presentationDispatcher).collect { snapshot ->
                    // Runs on Main: this check-and-publish cannot interleave with onQueryChanged/retry.
                    val current = requests.value
                    // Publish only a phase produced for the current request; an older phase paired with the current
                    // request (combine can see it before the new Loading phase) is never shown.
                    if (snapshot.generation == current.generation &&
                        snapshot.phase.generation == current.generation &&
                        snapshot.query == rawQuery.value
                    ) {
                        publishedPhase = snapshot.phase
                        _uiState.value = snapshot.state
                    }
                }
            }

        private fun retryOfflineAfterReconnect() {
            val current = requests.value
            val phase = publishedPhase
            if (!current.isSearchable || phase.generation != current.generation || phase !is SearchPhase.Offline) return
            requests.value =
                SearchRequest(
                    normalizedQuery = current.normalizedQuery,
                    generation = generationCounter.incrementAndGet(),
                    debounced = false,
                    explicitRetry = false,
                )
        }

        private fun searchPhaseFlow(): Flow<SearchPhase> =
            requests.flatMapLatest { request ->
                if (!request.isSearchable) {
                    flowOf<SearchPhase>(SearchPhase.Idle(request.generation))
                } else {
                    flow {
                        emit(
                            SearchPhase.Loading(
                                generation = request.generation,
                                query = request.normalizedQuery,
                                previousResults = request.previousResults,
                            ),
                        )
                        if (request.debounced) {
                            delay(DEBOUNCE_MILLIS)
                        }
                        val settled = executeSearch(request)
                        currentCoroutineContext().ensureActive()
                        emit(settled)
                    }
                }
            }

        private suspend fun executeSearch(request: SearchRequest): SearchPhase {
            currentCoroutineContext().ensureActive()
            if (requests.value.generation != request.generation) return SearchPhase.Idle(request.generation)
            return traces.startCitySearch().measure { trace ->
                if (!online.value && !request.explicitRetry) {
                    val offlineError = WeatherError.Network(NetworkFailureKind.OFFLINE)
                    trace.onResult(DomainResult.Failure(offlineError), fromNetwork = false)
                    SearchPhase.Offline(request.generation, request.normalizedQuery, offlineError)
                } else {
                    val language = languageProvider.language()?.trim()?.takeIf { it.isNotEmpty() }
                    val result =
                        repository.search(
                            query = request.normalizedQuery,
                            near = shownPlace.value ?: lastChosenPlace.value,
                            limit = PlaceSearchRepository.DEFAULT_LIMIT,
                            language = language,
                        )
                    currentCoroutineContext().ensureActive()
                    if (requests.value.generation != request.generation) {
                        trace.onCancelled()
                        SearchPhase.Idle(request.generation)
                    } else {
                        trace.onResult(result, fromNetwork = true)
                        toSettledPhase(request, result)
                    }
                }
            }
        }

        companion object {
            const val DEBOUNCE_MILLIS: Long = 300L
            const val MIN_QUERY_LENGTH: Int = 2
            const val RECONNECT_DEBOUNCE_MILLIS: Long = 1_500L
        }
    }

internal fun reduceSearchState(
    query: String,
    request: SearchRequest,
    phase: SearchPhase,
    recentItems: List<PlaceSearchItemUi>,
): PlaceSearchUiState {
    val normalized = normalizeQuery(query)
    val content =
        when {
            !normalized.isSearchable() -> {
                idleOrRecent(recentItems)
            }

            request.normalizedQuery == normalized && phase.generation == request.generation -> {
                phase.toContent(recentItems)
            }

            else -> {
                // Never borrow rows from a phase of another request: only the rows captured when this request was
                // accepted may be shown while it is pending.
                val previousResults = if (request.normalizedQuery == normalized) request.previousResults else emptyList()
                PlaceSearchContent.Loading(query = normalized, previousResults = previousResults)
            }
        }
    return PlaceSearchUiState(
        query = query,
        content = content,
        recentSearches = recentItems,
    )
}

@Suppress("TooGenericExceptionCaught")
private inline fun <T> CitySearchTrace.measure(block: (CitySearchTrace) -> T): T =
    try {
        block(this)
    } catch (cancellation: CancellationException) {
        onCancelled()
        throw cancellation
    } catch (unexpected: Throwable) {
        onResult(DomainResult.Failure(WeatherError.Unknown()), fromNetwork = true)
        throw unexpected
    } finally {
        stop()
    }

private fun toSettledPhase(
    request: SearchRequest,
    result: DomainResult<List<Place>, WeatherError>,
): SearchPhase =
    when (result) {
        is DomainResult.Success -> {
            if (result.value.isEmpty()) {
                SearchPhase.Empty(request.generation, request.normalizedQuery)
            } else {
                SearchPhase.Results(request.generation, request.normalizedQuery, result.value.toSearchItems())
            }
        }

        is DomainResult.Failure -> {
            val error = result.error
            if (error is WeatherError.Network && error.kind == NetworkFailureKind.OFFLINE) {
                SearchPhase.Offline(request.generation, request.normalizedQuery, error)
            } else {
                SearchPhase.Error(request.generation, request.normalizedQuery, error)
            }
        }
    }

private fun SearchPhase.toContent(recentItems: List<PlaceSearchItemUi>): PlaceSearchContent =
    when (this) {
        is SearchPhase.Idle -> idleOrRecent(recentItems)
        is SearchPhase.Loading -> PlaceSearchContent.Loading(query, previousResults)
        is SearchPhase.Results -> PlaceSearchContent.Results(query, items)
        is SearchPhase.Empty -> PlaceSearchContent.Empty(query)
        is SearchPhase.Offline -> PlaceSearchContent.Offline(query, error)
        is SearchPhase.Error -> PlaceSearchContent.Error(query, error)
    }

private fun previousResultsFrom(content: PlaceSearchContent): List<PlaceSearchItemUi> =
    when (content) {
        is PlaceSearchContent.Results -> content.items
        is PlaceSearchContent.Loading -> content.previousResults
        else -> emptyList()
    }

/** Without the rows read from the library. */
private fun PlaceSearchUiState.withoutLibraryRows(): PlaceSearchUiState =
    copy(
        recentSearches = emptyList(),
        savedPlaces = emptyList(),
        content = if (content is PlaceSearchContent.Recent) PlaceSearchContent.Idle else content,
    )

private fun idleOrRecent(recentItems: List<PlaceSearchItemUi>): PlaceSearchContent =
    if (recentItems.isEmpty()) PlaceSearchContent.Idle else PlaceSearchContent.Recent(recentItems)

private fun initialUiState(query: String): PlaceSearchUiState {
    val normalized = normalizeQuery(query)
    val content =
        if (normalized.isSearchable()) {
            PlaceSearchContent.Loading(query = normalized)
        } else {
            PlaceSearchContent.Idle
        }
    return PlaceSearchUiState(query = query, content = content)
}

private fun normalizeQuery(query: String): String = Normalizer.normalize(query.trim(), Normalizer.Form.NFC)

private fun String.isSearchable(): Boolean = codePointCount(0, length) >= PlaceSearchViewModel.MIN_QUERY_LENGTH
