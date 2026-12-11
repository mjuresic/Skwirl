package com.mobile.skwirl.feature.journey.planner

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.journey.route.near
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class JourneySearchState(
    val slot: PlaceSlot,
    val query: String = "",
    val status: SearchStatus = SearchStatus.Idle,
)

internal sealed interface SearchStatus {
    data object Idle : SearchStatus

    data object Loading : SearchStatus

    data class Matches(
        val places: List<Place>,
    ) : SearchStatus

    data class Failed(
        val error: WeatherError,
    ) : SearchStatus
}

/** @param near the point results are ranked around, read for each search. */
internal class JourneySearch(
    private val repository: PlaceSearchRepository,
    private val scope: CoroutineScope,
    private val near: () -> Coordinates? = { null },
) {
    private val mutableState = MutableStateFlow<JourneySearchState?>(null)
    val state = mutableState.asStateFlow()
    private var request: Job? = null

    fun open(slot: PlaceSlot) {
        request?.cancel()
        mutableState.value = JourneySearchState(slot)
    }

    fun close() {
        request?.cancel()
        mutableState.value = null
    }

    fun query(
        text: String,
        language: String,
        immediate: Boolean = false,
    ) {
        val query = text.take(MAX_QUERY_LENGTH)
        val current = mutableState.value?.takeUnless { !immediate && query == it.query } ?: return
        request?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < MIN_QUERY_LENGTH) {
            mutableState.value = current.copy(query = query, status = SearchStatus.Idle)
            return
        }
        val pending = current.copy(query = query, status = SearchStatus.Loading)
        mutableState.value = pending
        request =
            scope.launch {
                if (!immediate) delay(DEBOUNCE_MS)
                val result = repository.search(trimmed, language = language, near = near())
                ensureActive()
                val status =
                    when (result) {
                        is DomainResult.Success -> SearchStatus.Matches(result.value.toList())
                        is DomainResult.Failure -> SearchStatus.Failed(result.error)
                    }
                mutableState.value = pending.copy(status = status)
            }
    }

    fun selection(place: Place): PlaceSlot? {
        val current = mutableState.value
        val matches = current?.status as? SearchStatus.Matches
        return current?.slot?.takeIf { matches?.places?.contains(place) == true }
    }

    private companion object {
        const val MIN_QUERY_LENGTH = 2
        const val MAX_QUERY_LENGTH = 120
        const val DEBOUNCE_MS = 300L
    }
}
