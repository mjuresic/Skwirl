package com.mobile.skwirl.feature.journey.route

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.SavedStateHandle
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.JourneyPlan
import com.mobile.skwirl.core.domain.journey.RouteRepository
import com.mobile.skwirl.core.domain.location.LocatedName
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.route.ProvidedRoute
import com.mobile.skwirl.core.domain.route.RoadSpan
import com.mobile.skwirl.core.domain.route.RouteTowns
import com.mobile.skwirl.feature.journey.JourneyViewModel
import com.mobile.skwirl.feature.journey.PlanningState
import com.mobile.skwirl.feature.journey.checkpoints.TimelineSampleDeparture
import com.mobile.skwirl.feature.journey.checkpoints.TimelineSampleDraft
import com.mobile.skwirl.feature.journey.checkpoints.checkpointTitle
import com.mobile.skwirl.feature.journey.checkpoints.timelineSamplePlan
import com.mobile.skwirl.feature.journey.trips.FakeTripLibrary
import com.mobile.skwirl.feature.journey.trips.NoPlaceSearch
import com.mobile.skwirl.feature.journey.trips.savedTrip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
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

/** "A6 · near Delnice" instead of "Checkpoint 5" between places (V-011). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS")
class JourneyRoadsideTest {
    @get:Rule
    val compose = createComposeRule()

    // Two-hour legs, so there are checkpoints between the places.
    private val plan = runBlocking { timelineSamplePlan(legMeters = 150_000.0, legSeconds = 7_200.0) }
    private val checkpoints = plan.initialEvaluation.checkpoints
    private val between =
        checkpoints.filterIndexed { index, step ->
            index != 0 && index != checkpoints.lastIndex && step.assessed.checkpoint.completedLegIndex == null
        }

    @Test
    fun townsArriveAfterThePlanOnlyBetweenPlaces() =
        runTest {
            val asked = mutableListOf<Coordinates>()
            val towns =
                RouteTowns(
                    geocoder = { point ->
                        asked += point
                        LocatedName("Delnice", null, null, locality = "Delnice")
                    },
                )
            val ready = planWith(towns)
            assertTrue(between.isNotEmpty())
            assertEquals(between.map { it.assessed.checkpoint.position.point }.toSet(), ready.towns.keys)
            assertTrue(ready.towns.values.all { it == "Delnice" })
            // Origin, stop and destination have their own names: never looked up.
            assertTrue(asked.size <= between.size)
        }

    @Test
    fun offlineTheCheckpointsKeepTheirDistance() =
        runTest {
            val ready = planWith(RouteTowns(geocoder = { null }))
            assertEquals(emptyMap<Coordinates, String>(), ready.towns)
        }

    @Test
    fun titleShowsRoadAndTownOrFallsBackToTheNumber() {
        val step = between.first()
        val index = checkpoints.indexOf(step)
        val provided = plan.providedRoute
        val withRoad =
            ProvidedRoute(
                provided.route,
                provided.snappedWaypoints,
                provided.source,
                listOf(RoadSpan(0.0, provided.route.totalMeters, "A6", null)),
            )
        val point = step.assessed.checkpoint.position.point
        val titles = mutableListOf<String>()
        compose.setContent {
            SkwirlTheme {
                titles +=
                    checkpointTitle(
                        step,
                        index,
                        checkpoints.lastIndex,
                        TimelineSampleDraft,
                        RoadsideNames(
                            withRoad,
                            mapOf(point to "Delnice"),
                        ),
                    )
                titles += checkpointTitle(step, index, checkpoints.lastIndex, TimelineSampleDraft, RoadsideNames(withRoad, emptyMap()))
                titles += checkpointTitle(step, index, checkpoints.lastIndex, TimelineSampleDraft)
                // A place keeps its name even on a named road.
                titles +=
                    checkpointTitle(checkpoints.first(), 0, checkpoints.lastIndex, TimelineSampleDraft, RoadsideNames(withRoad, emptyMap()))
            }
        }
        compose.waitForIdle()
        assertEquals(
            listOf("A6 · near Delnice", "A6", "Checkpoint ${index + 1}", "From · ${TimelineSampleDraft.origin?.name}"),
            titles.take(4),
        )
    }

    private suspend fun kotlinx.coroutines.test.TestScope.planWith(towns: RouteTowns): PlanningState.Ready {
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
                    routeTowns = towns,
                )
            model.openSavedTrip(checkNotNull(TimelineSampleDraft.savedTrip()))
            advanceUntilIdle()
            return model.state.value.planning as PlanningState.Ready
        } finally {
            Dispatchers.resetMain()
        }
    }
}
