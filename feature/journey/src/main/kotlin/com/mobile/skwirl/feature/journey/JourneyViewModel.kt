package com.mobile.skwirl.feature.journey

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.domain.journey.JourneyEvaluation
import com.mobile.skwirl.core.domain.journey.JourneyInputs
import com.mobile.skwirl.core.domain.journey.JourneyPlan
import com.mobile.skwirl.core.domain.journey.JourneyPlanError
import com.mobile.skwirl.core.domain.journey.RoadStructureSource
import com.mobile.skwirl.core.domain.journey.RouteRepository
import com.mobile.skwirl.core.domain.journey.SavedJourney
import com.mobile.skwirl.core.domain.journey.SavedJourneyLibrary
import com.mobile.skwirl.core.domain.journey.SavedJourneyToggle
import com.mobile.skwirl.core.domain.journey.departureSlotIndices
import com.mobile.skwirl.core.domain.journey.evaluateDepartureSlot
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.route.RoutePoint
import com.mobile.skwirl.core.domain.route.RouteTowns
import com.mobile.skwirl.feature.journey.checkpoints.checkpointId
import com.mobile.skwirl.feature.journey.departure.JourneyDepartureSelection
import com.mobile.skwirl.feature.journey.departure.SmartDeparture
import com.mobile.skwirl.feature.journey.departure.rankPlanDepartures
import com.mobile.skwirl.feature.journey.planner.InputIssue
import com.mobile.skwirl.feature.journey.planner.JourneyDraft
import com.mobile.skwirl.feature.journey.planner.JourneySavedState
import com.mobile.skwirl.feature.journey.planner.JourneySearch
import com.mobile.skwirl.feature.journey.planner.MAX_DURATION_LENGTH
import com.mobile.skwirl.feature.journey.planner.MAX_STOPS
import com.mobile.skwirl.feature.journey.planner.PlaceSlot
import com.mobile.skwirl.feature.journey.planner.StopDraft
import com.mobile.skwirl.feature.journey.route.JourneyMapTiming
import com.mobile.skwirl.feature.journey.route.RoadStatus
import com.mobile.skwirl.feature.journey.route.RoadsideNames
import com.mobile.skwirl.feature.journey.route.StructureLookup
import com.mobile.skwirl.feature.journey.route.near
import com.mobile.skwirl.feature.journey.trips.savedTrip
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
        return if (ready.evaluation.checkpoints.any { it.checkpointId == id }) {
            copy(planning = ready.copy(selectedCheckpointId = id))
        } else {
            this
        }
    }

    fun setStarted(started: Boolean): JourneyUiState {
        val ready = planning as? PlanningState.Ready ?: return this
        return if (started && !ready.canStart) this else copy(planning = ready.copy(started = started))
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
        val departure: JourneyDepartureSelection = JourneyDepartureSelection(plan.initialEvaluation),
        val refreshing: Boolean = false,
        val refreshError: JourneyPlanError? = null,
        val smartDeparture: SmartDeparture = SmartDeparture(),
        /** The nearest town per checkpoint position, filled in after the plan is shown (V-011). */
        val towns: Map<RoutePoint, String> = emptyMap(),
        /** Long bridges and tunnels on the route, looked up after the plan is shown (V-012). */
        val structures: StructureLookup = StructureLookup.Pending,
    ) : PlanningState {
        val evaluation: JourneyEvaluation get() = departure.evaluation
        val isDeparturePending: Boolean get() = departure.slot != departure.evaluatedSlot
        val canAdjustDeparture: Boolean get() = !refreshing && !started
        val roadside: RoadsideNames get() = RoadsideNames(plan.providedRoute, towns)

        /** Live incidents and exposed bridges for the selected departure: the weather moves with it, so must this. */
        val road: RoadStatus get() = RoadStatus.of(structures, plan, evaluation)
        val canStart: Boolean get() = !refreshing && !isDeparturePending

        /** When a started trip left: the departure it is being driven with. */
        val startedDeparture: Instant? get() = evaluation.departure.takeIf { started }
    }
}

// Keep the planner's UI event handlers on its lifecycle owner.
@Suppress("TooManyFunctions")
@HiltViewModel
internal class JourneyViewModel(
    private val savedState: SavedStateHandle,
    searchRepository: PlaceSearchRepository,
    private val routeRepository: RouteRepository,
    private val tripLibrary: SavedJourneyLibrary,
    private val clock: Clock,
    private val evaluationDispatcher: CoroutineDispatcher,
    private val mapTiming: JourneyMapTiming = JourneyMapTiming { awaitDraw -> awaitDraw() },
    private val routeTowns: RouteTowns = RouteTowns(geocoder = { null }),
    private val roadStructures: RoadStructureSource = RoadStructureSource { null },
    /** Where a new trip starts by default: the place last chosen on Weather, often the user's own location. */
    private val defaultOrigin: suspend () -> Place? = { null },
) : ViewModel() {
    // Hilt's entry point: one parameter per injected collaborator.
    @Suppress("LongParameterList")
    @Inject
    constructor(
        savedState: SavedStateHandle,
        searchRepository: PlaceSearchRepository,
        routeRepository: RouteRepository,
        tripLibrary: SavedJourneyLibrary,
        clock: Clock,
        mapTiming: JourneyMapTiming,
        routeTowns: RouteTowns,
        roadStructures: RoadStructureSource,
        places: PlaceLibrary,
    ) : this(
        savedState,
        searchRepository,
        routeRepository,
        tripLibrary,
        clock,
        Dispatchers.Default.limitedParallelism(1),
        mapTiming,
        routeTowns,
        roadStructures,
        { places.selected.first() },
    )

    private val restored = JourneySavedState.decode(savedState.get<Any>(JourneySavedState.KEY) as? Bundle)
    private val mutableState = MutableStateFlow(JourneyUiState(restored ?: JourneyDraft()))
    val state = mutableState.asStateFlow()

    // Places near the trip's start rank first: "Vrh" from Krk is the village on Krk.
    val search =
        JourneySearch(searchRepository, viewModelScope) {
            state.value.draft.origin
                ?.coordinates
        }
    private var nextStopId = restored?.stops.orEmpty().size
    private var validationAttempt = 0
    private var request: Job? = null
    private var departureRequest: Job? = null
    private var rankingRequest: Job? = null
    private var mapTrace: Job? = null
    private var townRequest: Job? = null
    private var structureRequest: Job? = null
    private var mapDrawn: CompletableDeferred<Unit>? = null

    /** Trips kept on the device (V-010), newest first. */
    val savedTrips: StateFlow<List<SavedJourney>> =
        tripLibrary.saved.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SAVED_TRIPS_STOP_TIMEOUT_MS), emptyList())
    private val tripNotices = Channel<TripNotice>(Channel.BUFFERED)

    /** One-off messages about saved-trip writes, each shown once. */
    val notices: Flow<TripNotice> = tripNotices.receiveAsFlow()

    init {
        val trip = JourneySavedState.decodeTrip(savedState.get<Any>(JourneySavedState.TRIP_KEY) as? Bundle)
        when {
            restored == null -> prefillOrigin()
            trip != null -> resume(trip)
        }
    }

    /** Saves the drafted trip, or removes it when exactly this trip is already saved. */
    fun toggleSavedTrip() {
        val trip = state.value.draft.savedTrip() ?: return
        tripChange {
            when (val result = tripLibrary.toggle(trip)) {
                SavedJourneyToggle.Saved -> TripNotice.Saved
                is SavedJourneyToggle.Removed -> TripNotice.Removed(result.journey, result.index)
            }
        }
    }

    fun removeSavedTrip(trip: SavedJourney) =
        tripChange {
            // What was actually stored, not the row on screen, which can be older: Undo must not bring back stale stops.
            tripLibrary.remove(trip)?.let { TripNotice.Removed(it.journey, it.index) }
        }

    /** Undo after a remove: the trip goes back where it was. */
    fun undoRemoveTrip(
        trip: SavedJourney,
        index: Int,
    ) = tripChange {
        tripLibrary.restore(trip, index)
        null
    }

    /** Fills the planner with a saved trip and plans it from now; a departure time is never saved. */
    fun openSavedTrip(trip: SavedJourney) {
        search.close()
        val stops = trip.stops.map { StopDraft(nextStopId++, it.place, it.dwell.toMinutes().toString()) }
        edit(JourneyDraft(trip.origin, stops, trip.destination))
        plan()
    }

    /** Writes are owned by the view model, so leaving the screen does not cancel them; a rolled-back write is reported. */
    private fun tripChange(action: suspend () -> TripNotice?) {
        viewModelScope.launch {
            val notice =
                try {
                    action()
                } catch (_: PlaceWriteFailure) {
                    TripNotice.WriteFailed
                }
            notice?.let { tripNotices.send(it) }
        }
    }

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
        rememberTrip()
    }

    fun now(): Instant = clock.instant()

    /** Fills in the demo trip and plans it, leaving now. Its route is bundled, so it plans offline too. */
    fun usePreset(preset: (Instant) -> JourneyInputs) {
        val inputs = preset(clock.instant())
        search.close()
        edit(
            JourneyDraft(
                origin = Place("Krk", inputs.displayZone, inputs.origin),
                destination = Place("Zagreb", inputs.displayZone, inputs.destination),
            ),
        )
        plan()
    }

    /** Clears the trip for a new one, starting from the default place. Saved trips are kept. */
    fun newJourney() {
        search.close()
        edit(JourneyDraft())
        prefillOrigin()
    }

    private fun prefillOrigin() {
        viewModelScope.launch {
            val origin = defaultOrigin() ?: return@launch
            // Only an untouched form takes it: the user may have chosen a place while the library was read.
            if (state.value.draft == JourneyDraft()) edit(JourneyDraft(origin = origin))
        }
    }

    fun plan() {
        val current = state.value
        if (current.planning == PlanningState.Loading || (current.planning as? PlanningState.Ready)?.refreshing == true) return
        when (val input = current.draft.toInputs(clock.instant())) {
            is DomainResult.Failure -> {
                mutableState.value = current.copy(validation = ValidationFeedback(input.error, ++validationAttempt))
            }

            // The draft keeps its departure mode: "leave now" stays now for the next attempt, only the plan holds the instant.
            is DomainResult.Success -> {
                edit(current.draft, PlanningState.Loading)
                startPlan(input.value)
            }
        }
    }

    /** Plans the trip that was on screen before the process died: a started trip keeps its departure and its state. */
    private fun resume(trip: JourneySavedState.Trip) {
        val departure = trip.startedDeparture ?: return plan()
        val draft = state.value.draft
        val inputs = (draft.toInputs(departure) as? DomainResult.Success)?.value ?: return
        mutableState.value = JourneyUiState(draft, PlanningState.Loading)
        startPlan(JourneyInputs(inputs.origin, inputs.destination, inputs.stops, departure, inputs.displayZone), started = true)
    }

    private fun startPlan(
        inputs: JourneyInputs,
        started: Boolean = false,
    ) {
        request =
            viewModelScope.launch {
                val result = routeRepository.plan(inputs)
                ensureActive()
                val status =
                    when (result) {
                        is DomainResult.Success -> PlanningState.Ready(result.value, started = started)
                        is DomainResult.Failure -> PlanningState.Failed(result.error)
                    }
                mutableState.value = state.value.copy(planning = status, validation = null)
                if (status is PlanningState.Ready) {
                    rememberTrip()
                    onPlanReady(status.plan)
                }
            }
    }

    /** Keeps the shown trip in saved state so it comes back after process death; editing the form forgets it. */
    private fun rememberTrip() {
        val ready = state.value.planning as? PlanningState.Ready
        savedState[JourneySavedState.TRIP_KEY] =
            ready?.let { JourneySavedState.encodeTrip(JourneySavedState.Trip(startedDeparture = it.startedDeparture)) }
    }

    fun selectDepartureSlot(
        slot: Int,
        commit: Boolean,
    ) {
        val ready =
            (state.value.planning as? PlanningState.Ready)
                ?.takeIf { it.canAdjustDeparture && slot in departureSlotIndices } ?: return
        if (slot == ready.departure.slot && !ready.departure.failed) {
            if (commit) finishDepartureSelection()
            return
        }
        departureRequest?.cancel()
        updateReady(
            ready.copy(
                departure = ready.departure.copy(slot = slot, committed = commit, failed = false),
                refreshError = null,
            ),
        )
        departureRequest =
            viewModelScope.launch {
                val result =
                    withContext(evaluationDispatcher) {
                        ready.plan.evaluateDepartureSlot(slot, clock.instant())
                    }
                ensureActive()
                val current = state.value.planning as? PlanningState.Ready ?: return@launch
                val selection = current.departure
                updateReady(
                    current.copy(
                        departure =
                            when (result) {
                                is DomainResult.Success -> {
                                    selection.copy(
                                        evaluatedSlot = slot,
                                        evaluation = result.value,
                                        announcement = if (selection.committed) result.value else selection.announcement,
                                    )
                                }

                                is DomainResult.Failure -> {
                                    selection.copy(slot = selection.evaluatedSlot, failed = true)
                                }
                            },
                    ),
                )
            }
    }

    fun finishDepartureSelection() {
        val ready = state.value.planning as? PlanningState.Ready ?: return
        val selection = ready.departure
        if (ready.refreshing || selection.committed || selection.failed) return
        val announcement =
            if (selection.slot == selection.evaluatedSlot) selection.evaluation else selection.announcement
        updateReady(ready.copy(departure = selection.copy(committed = true, announcement = announcement)))
    }

    fun refreshDepartureAnchor() {
        val ready = state.value.planning as? PlanningState.Ready ?: return
        if (!ready.canAdjustDeparture) return
        departureRequest?.cancel()
        val original = ready.plan.inputs
        val inputs = JourneyInputs(original.origin, original.destination, original.stops, clock.instant(), original.displayZone)
        val departure = ready.departure.copy(slot = ready.departure.evaluatedSlot, committed = true, failed = false)
        updateReady(ready.copy(departure = departure, refreshing = true, refreshError = null))
        request =
            viewModelScope.launch {
                val result = routeRepository.plan(inputs)
                ensureActive()
                val current = state.value.planning as? PlanningState.Ready ?: return@launch
                when (result) {
                    is DomainResult.Success -> {
                        // Refreshing re-anchors the trip at now, so the form's departure becomes "now" too.
                        val draft = state.value.draft.copy(departure = null)
                        savedState[JourneySavedState.KEY] = JourneySavedState.encode(draft)
                        val initial = result.value.initialEvaluation
                        val selection = JourneyDepartureSelection(initial, announcement = initial)
                        val smart = SmartDeparture(deadline = current.smartDeparture.deadline)
                        // Bridges and tunnels found for the old geometry only carry over when the road is the same.
                        val sameRoad = result.value.providedRoute.route.vertices == current.plan.providedRoute.route.vertices
                        val ready =
                            PlanningState.Ready(
                                result.value,
                                departure = selection,
                                smartDeparture = smart,
                                towns = current.towns,
                                structures = if (sameRoad) current.structures else StructureLookup.Pending,
                            )
                        val updated = JourneyUiState(draft, ready)
                        mutableState.value = current.selectedCheckpointId?.let(updated::selectCheckpoint) ?: updated
                        rememberTrip()
                        onPlanReady(result.value)
                    }

                    is DomainResult.Failure -> {
                        updateReady(current.copy(refreshing = false, refreshError = result.error))
                    }
                }
            }
    }

    /** Sets or clears the arrival deadline that filters Smart Departure options. It survives a refresh. */
    fun setArrivalDeadline(deadline: Instant?) {
        val ready = (state.value.planning as? PlanningState.Ready)?.takeIf { it.canAdjustDeparture } ?: return
        updateReady(ready.copy(smartDeparture = ready.smartDeparture.copy(deadline = deadline)))
    }

    /** Called on every draw of the route renderer; only the first draw per plan ends the `map_ready` measurement. */
    fun onMapDrawn() {
        mapDrawn?.complete(Unit)
    }

    private fun onPlanReady(plan: JourneyPlan) {
        rankingRequest?.cancel()
        mapTrace?.cancel()
        val drawn = CompletableDeferred<Unit>()
        mapDrawn = drawn
        mapTrace = viewModelScope.launch { mapTiming.measure { drawn.await() } }
        rankingRequest =
            viewModelScope.launch {
                val evaluatedAt = clock.instant()
                val ranked = withContext(evaluationDispatcher) { rankPlanDepartures(plan, evaluatedAt) }
                val current = state.value.planning as? PlanningState.Ready ?: return@launch
                if (current.plan !== plan) return@launch
                updateReady(current.copy(smartDeparture = current.smartDeparture.copy(ranked = ranked)))
            }
        townRequest?.cancel()
        townRequest = viewModelScope.launch { nameTowns(plan) }
        structureRequest?.cancel()
        structureRequest =
            viewModelScope.launch {
                val found = roadStructures.structuresAlong(plan.providedRoute.route)
                val current = state.value.planning as? PlanningState.Ready ?: return@launch
                if (current.plan !== plan) return@launch
                // A refresh keeps the last answer on screen; only a failure with nothing to show says "unavailable".
                val lookup =
                    when {
                        found != null -> StructureLookup.Found(found)
                        current.structures is StructureLookup.Found -> current.structures
                        else -> StructureLookup.Unavailable
                    }
                updateReady(current.copy(structures = lookup))
            }
    }

    /** Names the towns between the places, one by one as they come (V-011). Until then, or offline, a checkpoint shows its km. */
    private suspend fun nameTowns(plan: JourneyPlan) {
        val checkpoints = plan.initialEvaluation.checkpoints
        val between =
            checkpoints
                .filterIndexed { index, step ->
                    index != 0 && index != checkpoints.lastIndex && step.assessed.checkpoint.completedLegIndex == null
                }.map { it.assessed.checkpoint.position.point }
        for (point in between) {
            val town = routeTowns.townAt(point) ?: continue
            val current = state.value.planning as? PlanningState.Ready ?: return
            if (current.plan !== plan) return
            if (current.towns[point] != town) updateReady(current.copy(towns = current.towns + (point to town)))
        }
    }

    private fun cancelPlanWork() {
        request?.cancel()
        departureRequest?.cancel()
        rankingRequest?.cancel()
        townRequest?.cancel()
        structureRequest?.cancel()
        mapTrace?.cancel()
        mapDrawn = null
    }

    private fun updateReady(ready: PlanningState.Ready) {
        mutableState.value = state.value.copy(planning = ready)
    }

    private fun edit(
        draft: JourneyDraft,
        planning: PlanningState = PlanningState.Idle,
    ) {
        cancelPlanWork()
        savedState[JourneySavedState.KEY] = JourneySavedState.encode(draft)
        savedState[JourneySavedState.TRIP_KEY] = null
        mutableState.value = JourneyUiState(draft, planning)
    }
}

internal sealed interface TripNotice {
    data object Saved : TripNotice

    data class Removed(
        val trip: SavedJourney,
        val index: Int,
    ) : TripNotice

    data object WriteFailed : TripNotice
}

private const val SAVED_TRIPS_STOP_TIMEOUT_MS = 5_000L
