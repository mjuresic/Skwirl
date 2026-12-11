package com.mobile.skwirl.feature.journey.trips

import androidx.lifecycle.SavedStateHandle
import com.mobile.skwirl.core.domain.journey.JourneyPlanError
import com.mobile.skwirl.core.domain.journey.RouteRepository
import com.mobile.skwirl.core.domain.journey.SavedJourney
import com.mobile.skwirl.core.domain.journey.SavedJourneyLibrary
import com.mobile.skwirl.core.domain.journey.SavedJourneyStop
import com.mobile.skwirl.core.domain.journey.SavedJourneyToggle
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.feature.journey.JourneyViewModel
import com.mobile.skwirl.feature.journey.PlanningState
import com.mobile.skwirl.feature.journey.TripNotice
import com.mobile.skwirl.feature.journey.planner.JourneyDraft
import com.mobile.skwirl.feature.journey.planner.StopDraft
import com.mobile.skwirl.feature.journey.planner.testDeparture
import com.mobile.skwirl.feature.journey.planner.testDestination
import com.mobile.skwirl.feature.journey.planner.testOrigin
import com.mobile.skwirl.feature.journey.planner.testStop
import com.mobile.skwirl.feature.journey.route.near
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset

/** Saving, opening and removing trips from the planner (V-010). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class JourneySavedTripsTest {
    private val viaStop = SavedJourney(testOrigin, listOf(SavedJourneyStop(testStop, Duration.ofMinutes(20))), testDestination)

    @Test
    fun aWholeDraftIsSavable_aMissingPlaceOrBadStopTimeIsNot() {
        val draft = JourneyDraft(testOrigin, listOf(StopDraft(0, testStop, "20")), testDestination)
        assertEquals(viaStop, draft.savedTrip())
        assertNull(draft.copy(destination = null).savedTrip())
        assertNull(draft.copy(stops = listOf(StopDraft(0, null, "20"))).savedTrip())
        assertNull(draft.copy(stops = listOf(StopDraft(0, testStop, "abc"))).savedTrip())
    }

    @Test
    fun savingTwiceRemovesWithUndoThatPutsItBack() =
        withModel { model, library, notices ->
            model.openSavedTrip(viaStop)
            model.toggleSavedTrip()
            advanceUntilIdle()
            assertEquals(listOf(viaStop), library.saved.value)

            model.toggleSavedTrip()
            advanceUntilIdle()
            assertEquals(emptyList<SavedJourney>(), library.saved.value)

            model.undoRemoveTrip(viaStop, 0)
            advanceUntilIdle()
            assertEquals(listOf(viaStop), library.saved.value)
            assertEquals(listOf(TripNotice.Saved, TripNotice.Removed(viaStop, 0)), notices)
        }

    @Test
    fun changedStopTimeSavesAgainInsteadOfRemoving() =
        withModel { model, library, notices ->
            library.saved.value = listOf(viaStop)
            model.openSavedTrip(viaStop)
            model.setMinutes(
                model.state.value.draft.stops
                    .single()
                    .id,
                "45",
            )
            model.toggleSavedTrip()
            advanceUntilIdle()
            assertEquals(listOf(TripNotice.Saved), notices)
            assertEquals(
                listOf(Duration.ofMinutes(45)),
                library.saved.value
                    .single()
                    .stops
                    .map { it.dwell },
            )
        }

    @Test
    fun openingASavedTripFillsTheDraftAndPlansFromNow() =
        withModel { model, _, _ ->
            model.openSavedTrip(viaStop)
            advanceUntilIdle()
            val draft = model.state.value.draft
            assertEquals(testOrigin, draft.origin)
            assertEquals(listOf(testStop), draft.stops.map { it.place })
            assertEquals(listOf("20"), draft.stops.map { it.minutes })
            assertEquals(testDestination, draft.destination)
            // Planned at once, leaving now; the fake planner fails, which is enough to see that it ran.
            assertNull(draft.departure)
            assertEquals(PlanningState.Failed(JourneyPlanError.InvalidWaypoints), model.state.value.planning)
        }

    @Test
    fun undoAfterRemovingFromAnOlderListPutsBackTheTripAsStored() =
        withModel { model, library, notices ->
            val longerStop = SavedJourney(testOrigin, listOf(SavedJourneyStop(testStop, Duration.ofMinutes(45))), testDestination)
            library.saved.value = listOf(longerStop)
            // The sheet still shows the 20-minute version when the user removes it.
            model.removeSavedTrip(viaStop)
            advanceUntilIdle()
            assertEquals(listOf(TripNotice.Removed(longerStop, 0)), notices)

            model.undoRemoveTrip(longerStop, 0)
            advanceUntilIdle()
            assertEquals(listOf(longerStop), library.saved.value)
        }

    @Test
    fun aFailedWriteIsReported() =
        withModel { model, library, notices ->
            library.failWrites = true
            model.openSavedTrip(viaStop)
            model.toggleSavedTrip()
            model.removeSavedTrip(viaStop)
            advanceUntilIdle()
            assertEquals(listOf(TripNotice.WriteFailed, TripNotice.WriteFailed), notices)
        }

    private fun withModel(block: suspend TestScope.(JourneyViewModel, FakeTripLibrary, List<TripNotice>) -> Unit) =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            try {
                val library = FakeTripLibrary()
                val planner = RouteRepository { DomainResult.Failure(JourneyPlanError.InvalidWaypoints) }
                val model =
                    JourneyViewModel(
                        SavedStateHandle(),
                        NoPlaceSearch,
                        planner,
                        library,
                        Clock.fixed(testDeparture, ZoneOffset.UTC),
                        dispatcher,
                    )
                val notices = mutableListOf<TripNotice>()
                backgroundScope.launch { model.notices.toList(notices) }
                block(model, library, notices)
            } finally {
                Dispatchers.resetMain()
            }
        }
}

/** In memory, newest first, like the Room library; [failWrites] makes every write roll back. */
internal class FakeTripLibrary : SavedJourneyLibrary {
    override val saved: MutableStateFlow<List<SavedJourney>> = MutableStateFlow(emptyList())
    var failWrites = false

    override suspend fun save(journey: SavedJourney) =
        write { trips ->
            val index = trips.indexOfFirst { it.key == journey.key }
            if (index >= 0) trips.toMutableList().apply { set(index, journey) } else listOf(journey) + trips
        }

    override suspend fun remove(journey: SavedJourney): SavedJourneyToggle.Removed? {
        var removed: SavedJourneyToggle.Removed? = null
        write { trips ->
            val index = trips.indexOfFirst { it.key == journey.key }
            if (index >= 0) removed = SavedJourneyToggle.Removed(trips[index], index)
            trips.filterNot { it.key == journey.key }
        }
        return removed
    }

    override suspend fun toggle(journey: SavedJourney): SavedJourneyToggle =
        if (journey in saved.value) {
            checkNotNull(remove(journey))
        } else {
            save(journey)
            SavedJourneyToggle.Saved
        }

    override suspend fun restore(
        journey: SavedJourney,
        index: Int,
    ) = write { trips ->
        val others = trips.filterNot { it.key == journey.key }
        others.toMutableList().apply { add(index.coerceIn(0, others.size), journey) }
    }

    private fun write(change: (List<SavedJourney>) -> List<SavedJourney>) {
        if (failWrites) throw PlaceWriteFailure()
        saved.value = change(saved.value)
    }
}

internal object NoPlaceSearch : PlaceSearchRepository {
    override suspend fun search(
        query: String,
        limit: Int,
        language: String?,
        near: Coordinates?,
    ): DomainResult.Success<List<Place>> = DomainResult.Success(emptyList())
}
