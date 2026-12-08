package com.mobile.skwirl.feature.weather.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.dashboard.PresentationDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer
import javax.inject.Inject

internal const val SEARCH_QUERY_KEY = "weather.search.query"
private const val STOP_TIMEOUT_MILLIS = 5_000L

private sealed interface SearchTrigger {
    data object BelowMinLength : SearchTrigger

    data class Search(
        val normalizedQuery: String,
        val attempt: Int,
        val debounced: Boolean,
    ) : SearchTrigger
}

private sealed interface SearchPhase {
    data object Idle : SearchPhase

    data class Loading(
        val query: String,
        val previousResults: List<PlaceSearchItemUi>,
    ) : SearchPhase

    data class Results(
        val query: String,
        val items: List<PlaceSearchItemUi>,
    ) : SearchPhase

    data class Empty(
        val query: String,
    ) : SearchPhase

    data class Offline(
        val query: String,
        val error: WeatherError.Network,
    ) : SearchPhase

    data class Error(
        val query: String,
        val error: WeatherError,
    ) : SearchPhase
}

/**
 * State holder for city search (SPEC §5.2, docs/design/SCREENS.md §2).
 *
 * Collect [uiState] with `collectAsStateWithLifecycle()`: recent searches and active requests stay alive only while
 * collected (plus five seconds for a configuration change). The current query survives process death via
 * [SavedStateHandle].
 *
 * Search results are never selected automatically; call [select] on explicit user action to emit
 * [PlaceSearchEvent.PlaceSelected] via [events].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlaceSearchViewModel
    @Inject
    constructor(
        private val savedState: SavedStateHandle,
        private val repository: PlaceSearchRepository,
        private val recentSearches: RecentSearches,
        private val languageProvider: SearchLanguageProvider,
        @PresentationDispatcher presentationDispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val initialQuery: String = savedState.get<String>(SEARCH_QUERY_KEY).orEmpty()
        private val rawQuery = MutableStateFlow(initialQuery)
        private val searchTrigger = MutableStateFlow(initialTrigger(initialQuery))

        // Written only sequentially inside the presentation-dispatcher flatMapLatest pipeline.
        private var lastSettled: SearchPhase = SearchPhase.Idle
        private var settledTrigger: SearchTrigger? = null

        /** Synchronous query stream for text fields that should not wait on a background hop. */
        val query: StateFlow<String> = rawQuery.asStateFlow()

        val uiState: StateFlow<PlaceSearchUiState> =
            combine(
                rawQuery,
                searchPhaseFlow(),
                recentSearches.recentPlaces.map { it.toSearchItems() },
                ::reduceSearchState,
            ).flowOn(presentationDispatcher)
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = initialUiState(initialQuery),
                )

        private val selectionEvents = Channel<PlaceSearchEvent>(capacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

        /**
         * One-off events delivered to a single collector at most once. Collect inside
         * `repeatOnLifecycle(Lifecycle.State.STARTED)` so selections are never consumed while hidden.
         */
        val events: Flow<PlaceSearchEvent> = selectionEvents.receiveAsFlow()

        /** Updates the search field text, persists it in [SavedStateHandle], and schedules or cancels search. */
        fun onQueryChanged(query: String) {
            savedState[SEARCH_QUERY_KEY] = query
            rawQuery.value = query
            val normalized = normalizeQuery(query)
            searchTrigger.value =
                if (normalized.isSearchable()) {
                    val current = searchTrigger.value
                    if (current is SearchTrigger.Search && current.normalizedQuery == normalized) {
                        current
                    } else {
                        SearchTrigger.Search(normalizedQuery = normalized, attempt = 0, debounced = true)
                    }
                } else {
                    SearchTrigger.BelowMinLength
                }
        }

        /** Clears the search field and cancels any pending or in-flight search immediately. */
        fun clearQuery() {
            onQueryChanged("")
        }

        /** Re-runs the current searchable query immediately. No-op when below minimum length or already loading. */
        fun retry() {
            val normalized = normalizeQuery(rawQuery.value)
            if (!normalized.isSearchable()) return
            val currentContent = uiState.value.content
            if (currentContent is PlaceSearchContent.Loading && currentContent.query == normalized) return
            val nextAttempt =
                when (val current = searchTrigger.value) {
                    is SearchTrigger.Search -> current.attempt + 1
                    is SearchTrigger.BelowMinLength -> 1
                }
            searchTrigger.value =
                SearchTrigger.Search(
                    normalizedQuery = normalized,
                    attempt = nextAttempt,
                    debounced = false,
                )
        }

        /** Records [place] in recent searches and emits [PlaceSearchEvent.PlaceSelected] on [events]. */
        fun select(place: Place) {
            selectionEvents.trySend(PlaceSearchEvent.PlaceSelected(place))
            viewModelScope.launch {
                recentSearches.record(place)
            }
        }

        /** Clears all recorded recent searches. */
        fun clearRecentSearches() {
            viewModelScope.launch {
                recentSearches.clear()
            }
        }

        private fun searchPhaseFlow(): Flow<SearchPhase> =
            searchTrigger.flatMapLatest { trigger ->
                when (trigger) {
                    is SearchTrigger.BelowMinLength -> {
                        lastSettled = SearchPhase.Idle
                        settledTrigger = trigger
                        flowOf<SearchPhase>(SearchPhase.Idle)
                    }

                    is SearchTrigger.Search -> {
                        if (trigger == settledTrigger) {
                            flowOf(lastSettled)
                        } else {
                            searchFor(trigger)
                        }
                    }
                }
            }

        private fun searchFor(trigger: SearchTrigger.Search): Flow<SearchPhase> =
            flow {
                if (trigger.debounced) {
                    emit(lastSettled)
                    delay(DEBOUNCE_MILLIS)
                }
                val previousResults = (lastSettled as? SearchPhase.Results)?.items.orEmpty()
                emit(
                    SearchPhase.Loading(
                        query = trigger.normalizedQuery,
                        previousResults = previousResults,
                    ),
                )
                val settled = executeSearch(trigger.normalizedQuery)
                currentCoroutineContext().ensureActive()
                lastSettled = settled
                settledTrigger = trigger
                emit(settled)
            }

        private suspend fun executeSearch(normalizedQuery: String): SearchPhase {
            val language = languageProvider.language()?.trim()?.takeIf { it.isNotEmpty() }
            return when (
                val result =
                    repository.search(
                        query = normalizedQuery,
                        limit = PlaceSearchRepository.DEFAULT_LIMIT,
                        language = language,
                    )
            ) {
                is DomainResult.Success -> {
                    if (result.value.isEmpty()) {
                        SearchPhase.Empty(normalizedQuery)
                    } else {
                        SearchPhase.Results(normalizedQuery, result.value.toSearchItems())
                    }
                }

                is DomainResult.Failure -> {
                    val error = result.error
                    if (error is WeatherError.Network && error.kind == NetworkFailureKind.OFFLINE) {
                        SearchPhase.Offline(normalizedQuery, error)
                    } else {
                        SearchPhase.Error(normalizedQuery, error)
                    }
                }
            }
        }

        companion object {
            const val DEBOUNCE_MILLIS: Long = 300L
            const val MIN_QUERY_LENGTH: Int = 2
        }
    }

private fun reduceSearchState(
    query: String,
    phase: SearchPhase,
    recentItems: List<PlaceSearchItemUi>,
): PlaceSearchUiState {
    val content =
        if (!normalizeQuery(query).isSearchable()) {
            idleOrRecent(recentItems)
        } else {
            when (phase) {
                is SearchPhase.Idle -> idleOrRecent(recentItems)
                is SearchPhase.Loading -> PlaceSearchContent.Loading(phase.query, phase.previousResults)
                is SearchPhase.Results -> PlaceSearchContent.Results(phase.query, phase.items)
                is SearchPhase.Empty -> PlaceSearchContent.Empty(phase.query)
                is SearchPhase.Offline -> PlaceSearchContent.Offline(phase.query, phase.error)
                is SearchPhase.Error -> PlaceSearchContent.Error(phase.query, phase.error)
            }
        }
    return PlaceSearchUiState(
        query = query,
        content = content,
        recentSearches = recentItems,
    )
}

private fun idleOrRecent(recentItems: List<PlaceSearchItemUi>): PlaceSearchContent =
    if (recentItems.isEmpty()) PlaceSearchContent.Idle else PlaceSearchContent.Recent(recentItems)

private fun initialTrigger(query: String): SearchTrigger {
    val normalized = normalizeQuery(query)
    return if (normalized.isSearchable()) {
        SearchTrigger.Search(normalizedQuery = normalized, attempt = 0, debounced = false)
    } else {
        SearchTrigger.BelowMinLength
    }
}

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
