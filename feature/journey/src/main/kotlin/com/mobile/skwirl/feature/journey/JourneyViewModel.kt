package com.mobile.skwirl.feature.journey

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.domain.journey.JourneyInputs
import com.mobile.skwirl.core.domain.journey.JourneyPlan
import com.mobile.skwirl.core.domain.journey.JourneyPlanError
import com.mobile.skwirl.core.domain.journey.RouteRepository
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.result.DomainResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

internal data class JourneyUiState(
    val draft: JourneyDraft = JourneyDraft(),
    val planning: PlanningState = PlanningState.Idle,
    val validation: ValidationFeedback? = null,
) {
    fun selectCheckpoint(id: Long): JourneyUiState {
        val ready = planning as? PlanningState.Ready ?: return this
        return if (ready.plan.initialEvaluation.checkpoints
                .any { it.checkpointId == id }
        ) {
            copy(planning = ready.copy(selectedCheckpointId = id))
        } else {
            this
        }
    }

    fun setStarted(started: Boolean): JourneyUiState {
        val ready = planning as? PlanningState.Ready ?: return this
        return copy(planning = ready.copy(started = started))
    }
}

internal data class ValidationFeedback(
    val issue: InputIssue,
    val attempt: Int,
)

internal sealed interface PlanningState {
    data object Idle : PlanningState

    data object Loading : PlanningState

    data class Failed(
        val error: JourneyPlanError,
    ) : PlanningState

    data class Ready(
        val plan: JourneyPlan,
        val selectedCheckpointId: Long? = null,
        val started: Boolean = false,
    ) : PlanningState
}

// Keep the planner's UI event handlers on its lifecycle owner.
@Suppress("TooManyFunctions")
@HiltViewModel
internal class JourneyViewModel
    @Inject
    constructor(
        private val savedState: SavedStateHandle,
        searchRepository: PlaceSearchRepository,
        private val routeRepository: RouteRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val restored = JourneySavedState.decode(savedState.get<Any>(JourneySavedState.KEY) as? Bundle)
        private val mutableState = MutableStateFlow(JourneyUiState(restored ?: JourneyDraft()))
        val state = mutableState.asStateFlow()
        val search = JourneySearch(searchRepository, viewModelScope)
        private var nextStopId = restored?.stops.orEmpty().size
        private var validationAttempt = 0
        private var request: Job? = null

        fun choosePlace(place: Place) {
            val slot = search.selection(place) ?: return
            search.close()
            edit(state.value.draft.withPlace(slot, place))
        }

        fun addStop() {
            val draft = state.value.draft
            if (draft.stops.size < MAX_STOPS) edit(draft.copy(stops = draft.stops + StopDraft(nextStopId++)))
        }

        fun removeStop(id: Int) {
            val draft = state.value.draft
            if (search.state.value?.slot == PlaceSlot.Stop(id)) search.close()
            edit(draft.copy(stops = draft.stops.filterNot { it.id == id }))
        }

        fun moveStop(
            id: Int,
            earlier: Boolean,
        ) {
            val draft = state.value.draft
            val index = draft.stops.indexOfFirst { it.id == id }
            val target = if (earlier) index - 1 else index + 1
            if (index < 0 || target !in draft.stops.indices) return
            val reordered = draft.stops.toMutableList()
            reordered.add(target, reordered.removeAt(index))
            edit(draft.copy(stops = reordered.toList()))
        }

        fun setMinutes(
            id: Int,
            minutes: String,
        ) {
            val draft = state.value.draft
            val stops = draft.stops.map { if (it.id == id) it.copy(minutes = minutes.take(MAX_DURATION_LENGTH)) else it }
            edit(draft.copy(stops = stops))
        }

        fun changeDeparture(departure: Instant?) = edit(state.value.draft.copy(departure = departure))

        fun selectCheckpoint(id: Long) {
            mutableState.value = state.value.selectCheckpoint(id)
        }

        fun setStarted(started: Boolean) {
            mutableState.value = state.value.setStarted(started)
        }

        fun now(): Instant = clock.instant()

        fun usePreset(preset: (Instant) -> JourneyInputs) {
            val inputs = preset(clock.instant())
            search.close()
            edit(
                JourneyDraft(
                    origin = Place("Krk", inputs.displayZone, inputs.origin),
                    destination = Place("Zagreb", inputs.displayZone, inputs.destination),
                    departure = inputs.departure,
                ),
            )
        }

        fun plan() {
            val current = state.value
            if (current.planning == PlanningState.Loading) return
            when (val input = current.draft.toInputs(clock.instant())) {
                is DomainResult.Failure -> {
                    mutableState.value = current.copy(validation = ValidationFeedback(input.error, ++validationAttempt))
                }

                is DomainResult.Success -> {
                    val draft = state.value.draft.copy(departure = input.value.departure)
                    edit(draft, PlanningState.Loading)
                    request =
                        viewModelScope.launch {
                            val result = routeRepository.plan(input.value)
                            ensureActive()
                            val status =
                                when (result) {
                                    is DomainResult.Success -> PlanningState.Ready(result.value)
                                    is DomainResult.Failure -> PlanningState.Failed(result.error)
                                }
                            mutableState.value = JourneyUiState(draft, status)
                        }
                }
            }
        }

        private fun edit(
            draft: JourneyDraft,
            planning: PlanningState = PlanningState.Idle,
        ) {
            request?.cancel()
            savedState[JourneySavedState.KEY] = JourneySavedState.encode(draft)
            mutableState.value = JourneyUiState(draft, planning)
        }
    }
