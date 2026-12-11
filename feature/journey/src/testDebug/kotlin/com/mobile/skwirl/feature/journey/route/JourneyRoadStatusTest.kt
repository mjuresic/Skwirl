package com.mobile.skwirl.feature.journey.route

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.SavedStateHandle
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.hazard.HazardKind
import com.mobile.skwirl.core.domain.hazard.HazardReason
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.JourneyPlan
import com.mobile.skwirl.core.domain.journey.RoadIncident
import com.mobile.skwirl.core.domain.journey.RoadIncidentKind
import com.mobile.skwirl.core.domain.journey.RoadNotice
import com.mobile.skwirl.core.domain.journey.RoadStructure
import com.mobile.skwirl.core.domain.journey.RoadStructureKind
import com.mobile.skwirl.core.domain.journey.RoadStructureSource
import com.mobile.skwirl.core.domain.journey.RouteRepository
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.route.ProvidedRoute
import com.mobile.skwirl.core.domain.route.RoadSpan
import com.mobile.skwirl.feature.journey.JourneyViewModel
import com.mobile.skwirl.feature.journey.PlanningState
import com.mobile.skwirl.feature.journey.checkpoints.TimelineSampleDeparture
import com.mobile.skwirl.feature.journey.checkpoints.TimelineSampleDraft
import com.mobile.skwirl.feature.journey.checkpoints.timelineSamplePlan
import com.mobile.skwirl.feature.journey.trips.FakeTripLibrary
import com.mobile.skwirl.feature.journey.trips.NoPlaceSearch
import com.mobile.skwirl.feature.journey.trips.savedTrip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** Road status next to the weather (V-012): what was checked, what was found, and honesty when nothing was. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS")
class JourneyRoadStatusTest {
    @get:Rule
    val compose = createComposeRule()

    private val plan = runBlocking { timelineSamplePlan(legMeters = 150_000.0, legSeconds = 7_200.0) }
    private val bridge = RoadStructure(RoadStructureKind.BRIDGE, 10_000.0, 11_400.0, "Krčki most")
    private val gusts = HazardReason(HazardKind.WIND_GUST, Severity.HIGH)

    @Test
    fun structuresArriveAfterThePlan() =
        runTest {
            val ready = planWith { listOf(bridge) }
            assertEquals(StructureLookup.Found(listOf(bridge)), ready.structures)
        }

    @Test
    fun aFailedLookupIsUnavailableNotEmpty() =
        runTest {
            val ready = planWith { null }
            assertEquals(StructureLookup.Unavailable, ready.structures)
            assertEquals(false, ready.road.live)
        }

    @Test
    fun aCheckpointShowsOnlyTheNoticesOnItsStretch() {
        val evaluation = plan.initialEvaluation
        val distances = evaluation.checkpoints.map { it.assessed.checkpoint.position.distanceMeters }
        val atFirst = RoadIncident(RoadIncidentKind.WORKS, 0.0, 1.0, null)
        val atLast = RoadIncident(RoadIncidentKind.CLOSED, distances.last() - 1.0, distances.last(), null)
        val status = RoadStatus(StructureLookup.Pending, live = true, listOf(RoadNotice.Live(atFirst), RoadNotice.Live(atLast)))
        assertEquals(listOf(RoadNotice.Live(atFirst)), status.near(evaluation, 0))
        assertEquals(listOf(RoadNotice.Live(atLast)), status.near(evaluation, distances.lastIndex))
        assertEquals(emptyList<RoadNotice>(), status.near(evaluation, distances.size))
    }

    @Test
    fun summaryPutsClosuresFirstAndSaysWhatWasChecked() {
        val closed = RoadIncident(RoadIncidentKind.CLOSED, 40_000.0, 41_000.0, "Closed for maintenance")
        val status =
            RoadStatus(
                StructureLookup.Found(listOf(bridge)),
                live = true,
                listOf(RoadNotice.Exposed(bridge, gusts), RoadNotice.Live(closed)),
            )
        val provided = plan.providedRoute
        val roads = listOf(RoadSpan(0.0, provided.route.totalMeters, "A6", null))
        val roadside = RoadsideNames(ProvidedRoute(provided.route, provided.snappedWaypoints, provided.source, roads), emptyMap())
        compose.setContent { SkwirlTheme { RoadStatusSection(status, roadside) } }
        compose.onNodeWithText("Road closed · A6,", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Closed for maintenance", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Krčki most · strong gusts, may close to traffic").assertIsDisplayed()
        compose.onNodeWithText("Checked 1 long bridge and 0 tunnels against the forecast").assertIsDisplayed()
        compose.onNodeWithText("Fix the map", substring = true).assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithText("No closures", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun withoutLiveTrafficClosuresAreUnknownNeverNone() {
        val status = RoadStatus(StructureLookup.Pending, live = false, emptyList())
        compose.setContent { SkwirlTheme { RoadStatusSection(status, RoadsideNames.None) } }
        compose.onNodeWithText("No live traffic data: closures unknown").assertIsDisplayed()
        compose.onNodeWithText("Checking bridges and tunnels…").assertIsDisplayed()
    }

    @Test
    fun liveTrafficSaysWhenItWasChecked() {
        val checkedAt = ZonedDateTime.of(2026, 1, 2, 9, 30, 0, 0, ZoneOffset.UTC)
        val clear = RoadStatus(StructureLookup.Pending, live = true, emptyList(), checkedAt)
        compose.setContent { SkwirlTheme { RoadStatusSection(clear, RoadsideNames.None) } }
        val line = compose.onNodeWithText("No closures or roadworks reported at", substring = true)
        line.assertIsDisplayed()
        val text = line.fetchSemanticsNode().config[SemanticsProperties.Text].joinToString()
        assertTrue(text, text.contains("9:30") && text.endsWith("(Mapbox traffic)"))
    }

    private suspend fun TestScope.planWith(source: RoadStructureSource): PlanningState.Ready {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val sample: JourneyPlan = plan
            val model =
                JourneyViewModel(
                    SavedStateHandle(),
                    NoPlaceSearch,
                    RouteRepository { DomainResult.Success(sample) },
                    FakeTripLibrary(),
                    Clock.fixed(TimelineSampleDeparture, ZoneOffset.UTC),
                    dispatcher,
                    roadStructures = source,
                )
            model.openSavedTrip(checkNotNull(TimelineSampleDraft.savedTrip()))
            advanceUntilIdle()
            return model.state.value.planning as PlanningState.Ready
        } finally {
            Dispatchers.resetMain()
        }
    }
}
