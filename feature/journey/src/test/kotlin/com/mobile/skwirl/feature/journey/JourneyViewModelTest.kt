package com.mobile.skwirl.feature.journey

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mobile.skwirl.core.domain.journey.CheckpointForecast
import com.mobile.skwirl.core.domain.journey.JourneyInputs
import com.mobile.skwirl.core.domain.journey.JourneyPlanError
import com.mobile.skwirl.core.domain.journey.PlanningRouteRepository
import com.mobile.skwirl.core.domain.journey.RouteForecastRepository
import com.mobile.skwirl.core.domain.journey.RouteRepository
import com.mobile.skwirl.core.domain.journey.TimedCheckpoint
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.route.ProvidedRoute
import com.mobile.skwirl.core.domain.route.Route
import com.mobile.skwirl.core.domain.route.RouteLeg
import com.mobile.skwirl.core.domain.route.RouteProvider
import com.mobile.skwirl.core.domain.route.RouteProviderError
import com.mobile.skwirl.core.domain.route.RouteSource
import com.mobile.skwirl.core.domain.weather.WeatherSource
import com.mobile.skwirl.feature.journey.checkpoints.checkpointId
import com.mobile.skwirl.feature.journey.departure.departureSlotLocalTime
import com.mobile.skwirl.feature.journey.planner.InputProblem
import com.mobile.skwirl.feature.journey.planner.JourneyDraft
import com.mobile.skwirl.feature.journey.planner.PlaceSlot
import com.mobile.skwirl.feature.journey.planner.parcelRoundTrip
import com.mobile.skwirl.feature.journey.planner.testDeparture
import com.mobile.skwirl.feature.journey.planner.testDestination
import com.mobile.skwirl.feature.journey.planner.testOrigin
import com.mobile.skwirl.feature.journey.planner.testStop
import com.mobile.skwirl.feature.journey.route.JourneyMapTiming
import com.mobile.skwirl.feature.journey.route.near
import com.mobile.skwirl.feature.journey.trips.FakeTripLibrary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class JourneyViewModelTest {
    @Test
    fun restoresInputsAndReplansTheTripThroughNewActivityAndViewModel() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            try {
                var calls = 0
                val routeReady = CompletableDeferred<Unit>()
                val repository =
                    RouteRepository { inputs ->
                        calls++
                        routeReady.await()
                        fixturePlanner(dispatcher).plan(inputs)
                    }
                val first = Robolectric.buildActivity(ComponentActivity::class.java).setup()
                val model = viewModel(first.get(), repository)
                model.usePreset(::preset)
                model.addStop()
                model.addStop()
                val (firstId, secondId) =
                    model.state.value.draft.stops
                        .map { it.id }
                selectStop(model, firstId, testStop)
                selectStop(model, secondId, SecondStop)
                model.setMinutes(secondId, "15")
                model.moveStop(secondId, earlier = true)
                model.changeDeparture(testDeparture.plusSeconds(60))
                model.plan()
                runCurrent()
                assertEquals(PlanningState.Loading, model.state.value.planning)
                routeReady.complete(Unit)
                advanceUntilIdle()
                val plan = (model.state.value.planning as PlanningState.Ready).plan
                assertEquals(listOf(SecondStop.coordinates, testStop.coordinates), plan.inputs.stops.map { it.point })
                assertEquals(listOf(Duration.ofMinutes(15), Duration.ZERO), plan.inputs.stops.map { it.dwell })

                val saved = Bundle()
                first
                    .pause()
                    .saveInstanceState(saved)
                    .stop()
                    .destroy()
                val second = Robolectric.buildActivity(ComponentActivity::class.java).setup(parcelRoundTrip(saved))
                try {
                    val restored = viewModel(second.get(), repository)
                    advanceUntilIdle()
                    assertNotSame(model, restored)
                    assertRestored(model.state.value.draft, restored, plan.inputs.departure)
                    // The planned trip comes back by planning the restored form again; it was not started.
                    val replanned = restored.ready()
                    assertEquals(plan.inputs.stops, replanned.plan.inputs.stops)
                    assertEquals(plan.inputs.departure, replanned.plan.inputs.departure)
                    assertFalse(replanned.started)
                    assertEquals(2, calls)
                } finally {
                    second.pause().stop().destroy()
                }
            } finally {
                Dispatchers.resetMain()
            }
        }

    @Test
    fun validationAvoidsRequestsAndEditsClearFailure() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val host = Robolectric.buildActivity(ComponentActivity::class.java).setup()
            try {
                var calls = 0
                val error = JourneyPlanError.Routing(RouteProviderError.RoutingUnavailable)
                val model =
                    viewModel(host.get(), repository = {
                        calls++
                        DomainResult.Failure(error)
                    })
                model.plan()
                assertEquals(
                    InputProblem.MISSING_PLACE,
                    model.state.value.validation
                        ?.issue
                        ?.problem,
                )
                assertEquals(0, calls)
                model.usePreset(::preset)
                model.plan()
                advanceUntilIdle()
                assertEquals(PlanningState.Failed(error), model.state.value.planning)
                assertEquals(1, calls)
                model.addStop()
                assertEquals(PlanningState.Idle, model.state.value.planning)
                assertNull(model.state.value.validation)
            } finally {
                host.pause().stop().destroy()
                Dispatchers.resetMain()
            }
        }

    @Test
    fun departureReplayPublishesLatestSlotWithoutNewRoutingOrForecastRequests() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val host = Robolectric.buildActivity(ComponentActivity::class.java).setup()
            try {
                var routeCalls = 0
                var forecastCalls = 0
                var samples = 0
                val clock = MutableJourneyClock(testDeparture)
                val repository =
                    fixturePlanner(
                        dispatcher,
                        onRoute = { routeCalls++ },
                        onForecast = { forecastCalls++ },
                        onSample = { samples++ },
                    )
                val model = viewModel(host.get(), repository, clock, dispatcher)
                model.usePreset(::preset)
                model.plan()
                advanceUntilIdle()
                val initial = model.ready()
                val initialSampleCount = samples
                val checkpointId =
                    initial.evaluation.checkpoints
                        .last()
                        .checkpointId
                model.selectCheckpoint(checkpointId)

                for (slot in 1..48) model.selectDepartureSlot(slot, commit = false)
                advanceUntilIdle()
                val preview = model.ready()
                assertLatestDeparturePreview(initial, preview, checkpointId)
                assertEquals(initialSampleCount + preview.evaluation.checkpoints.size, samples)
                assertEquals(1, routeCalls)
                assertEquals(1, forecastCalls)

                model.finishDepartureSelection()
                assertEquals(preview.evaluation, model.ready().departure.announcement)
                model.selectDepartureSlot(47, commit = true)
                advanceUntilIdle()
                assertEquals(model.ready().evaluation, model.ready().departure.announcement)

                clock.time = testDeparture.plus(Duration.ofHours(2))
                model.selectDepartureSlot(46, commit = false)
                model.refreshDepartureAnchor()
                advanceUntilIdle()
                assertEquals(0, model.ready().departure.slot)
                assertEquals(clock.time, model.ready().evaluation.departure)
                // Refreshing re-anchors at now, so the form is back to "leave now".
                assertNull(model.state.value.draft.departure)
                assertEquals(model.ready().evaluation, model.ready().departure.announcement)
                assertEquals(2, routeCalls)
                assertEquals(2, forecastCalls)
            } finally {
                host.pause().stop().destroy()
                Dispatchers.resetMain()
            }
        }

    @Test
    fun startWaitsForDepartureEvaluation() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val host = Robolectric.buildActivity(ComponentActivity::class.java).setup()
            try {
                val model = viewModel(host.get(), fixturePlanner(dispatcher), MutableJourneyClock(testDeparture), dispatcher)
                model.usePreset(::preset)
                model.plan()
                advanceUntilIdle()
                model.selectDepartureSlot(1, commit = true)

                assertTrue(model.ready().isDeparturePending)
                model.setStarted(true)
                assertFalse(model.ready().started)

                advanceUntilIdle()
                assertFalse(model.ready().isDeparturePending)
                model.setStarted(true)
                assertTrue(model.ready().started)
                assertEquals(testDeparture.plus(Duration.ofMinutes(30)), model.ready().evaluation.departure)
            } finally {
                host.pause().stop().destroy()
                Dispatchers.resetMain()
            }
        }

    @Test
    fun smartDepartureRanksInTheViewModelAndKeepsTheDeadlineAcrossRefresh() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val host = Robolectric.buildActivity(ComponentActivity::class.java).setup()
            try {
                val clock = MutableJourneyClock(testDeparture)
                val model = viewModel(host.get(), fixturePlanner(dispatcher), clock, dispatcher)
                model.usePreset(::preset)
                model.plan()
                advanceUntilIdle()
                val ranked = requireNotNull(model.ready().smartDeparture.ranked)
                assertEquals(49, ranked.size)
                assertEquals((0..48).toSet(), ranked.map { it.slot }.toSet())

                val deadline = testDeparture.plus(Duration.ofHours(3))
                model.setArrivalDeadline(deadline)
                assertEquals(deadline, model.ready().smartDeparture.deadline)

                clock.time = testDeparture.plus(Duration.ofHours(1))
                model.refreshDepartureAnchor()
                advanceUntilIdle()
                val refreshed = model.ready().smartDeparture
                assertEquals(deadline, refreshed.deadline)
                assertEquals(clock.time, requireNotNull(refreshed.ranked).minOf { it.departure })

                model.setArrivalDeadline(null)
                assertNull(model.ready().smartDeparture.deadline)
                model.setStarted(true)
                model.setArrivalDeadline(deadline)
                assertNull(model.ready().smartDeparture.deadline)
            } finally {
                host.pause().stop().destroy()
                Dispatchers.resetMain()
            }
        }

    @Test
    fun mapReadySpansFromPublishedPlanToFirstDrawAndCancelsWhenReplaced() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val host = Robolectric.buildActivity(ComponentActivity::class.java).setup()
            try {
                val outcomes = mutableListOf<String>()
                val timing =
                    JourneyMapTiming { awaitDraw ->
                        try {
                            awaitDraw()
                            outcomes += "drawn"
                        } catch (cancelled: CancellationException) {
                            outcomes += "cancelled"
                            throw cancelled
                        }
                    }
                val model = viewModel(host.get(), fixturePlanner(dispatcher), dispatcher = dispatcher, mapTiming = timing)
                model.onMapDrawn()
                model.usePreset(::preset)
                model.plan()
                advanceUntilIdle()
                assertEquals(emptyList<String>(), outcomes)

                model.onMapDrawn()
                model.onMapDrawn()
                advanceUntilIdle()
                assertEquals(listOf("drawn"), outcomes)

                model.selectDepartureSlot(3, commit = true)
                advanceUntilIdle()
                model.onMapDrawn()
                advanceUntilIdle()
                assertEquals(listOf("drawn"), outcomes)

                model.plan()
                advanceUntilIdle()
                model.changeDeparture(testDeparture.plusSeconds(60))
                advanceUntilIdle()
                assertEquals(listOf("drawn", "cancelled"), outcomes)
            } finally {
                host.pause().stop().destroy()
                Dispatchers.resetMain()
            }
        }

    @Test
    fun failedRefreshKeepsThePlanAndReportsTheError() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val host = Robolectric.buildActivity(ComponentActivity::class.java).setup()
            try {
                val error = JourneyPlanError.Routing(RouteProviderError.RoutingUnavailable)
                var fail = false
                val planner = fixturePlanner(dispatcher)
                val repository =
                    RouteRepository { inputs -> if (fail) DomainResult.Failure(error) else planner.plan(inputs) }
                val model = viewModel(host.get(), repository, MutableJourneyClock(testDeparture), dispatcher)
                model.usePreset(::preset)
                model.plan()
                advanceUntilIdle()
                model.selectDepartureSlot(4, commit = true)
                advanceUntilIdle()
                val before = model.ready()

                fail = true
                model.refreshDepartureAnchor()
                assertTrue(model.ready().refreshing)
                assertFalse(model.ready().canStart)
                advanceUntilIdle()

                val after = model.ready()
                assertSame(before.plan, after.plan)
                assertEquals(4, after.departure.slot)
                assertEquals(before.evaluation, after.evaluation)
                assertFalse(after.refreshing)
                assertEquals(error, after.refreshError)
                assertTrue(after.canStart)
            } finally {
                host.pause().stop().destroy()
                Dispatchers.resetMain()
            }
        }

    @Test
    fun leaveNowRetriesFromTheCurrentTimeAfterAFailure() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val host = Robolectric.buildActivity(ComponentActivity::class.java).setup()
            try {
                val error = JourneyPlanError.Routing(RouteProviderError.Connection)
                var fail = true
                val planner = fixturePlanner(dispatcher)
                val clock = MutableJourneyClock(testDeparture)
                val model =
                    viewModel(
                        host.get(),
                        RouteRepository { if (fail) DomainResult.Failure(error) else planner.plan(it) },
                        clock,
                        dispatcher,
                    )
                model.usePreset(::preset)
                advanceUntilIdle()
                assertEquals(PlanningState.Failed(error), model.state.value.planning)
                assertNull(model.state.value.draft.departure)

                fail = false
                clock.time = testDeparture.plus(Duration.ofMinutes(10))
                model.plan()
                advanceUntilIdle()
                assertEquals(
                    clock.time,
                    model
                        .ready()
                        .plan.inputs.departure,
                )
                assertNull(model.state.value.draft.departure)
            } finally {
                host.pause().stop().destroy()
                Dispatchers.resetMain()
            }
        }

    @Test
    fun startedTripComesBackStartedWithItsDepartureAfterProcessDeath() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val error = JourneyPlanError.Routing(RouteProviderError.RoutingUnavailable)
            var fail = false
            val planner = fixturePlanner(dispatcher)
            val repository = RouteRepository { if (fail) DomainResult.Failure(error) else planner.plan(it) }
            val clock = MutableJourneyClock(testDeparture)
            val first = Robolectric.buildActivity(ComponentActivity::class.java).setup()
            try {
                val model = viewModel(first.get(), repository, clock, dispatcher)
                model.usePreset(::preset)
                advanceUntilIdle()
                model.setStarted(true)
                assertTrue(model.ready().started)

                val saved = Bundle()
                first
                    .pause()
                    .saveInstanceState(saved)
                    .stop()
                    .destroy()
                clock.time = testDeparture.plus(Duration.ofMinutes(40))
                val restored = recreate(saved) { viewModel(it, repository, clock, dispatcher) }
                assertTrue(restored.ready().started)
                assertEquals(testDeparture, restored.ready().evaluation.departure)

                // Without routing the trip cannot be rebuilt: the failure shows instead of an empty planner.
                fail = true
                val offline = recreate(saved) { viewModel(it, repository, clock, dispatcher) }
                assertEquals(PlanningState.Failed(error), offline.state.value.planning)
            } finally {
                Dispatchers.resetMain()
            }
        }

    @Test
    fun newTripsStartFromTheDefaultPlaceAndKeepWhatTheUserChose() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val host = Robolectric.buildActivity(ComponentActivity::class.java).setup()
            try {
                val model =
                    viewModel(host.get(), fixturePlanner(dispatcher), dispatcher = dispatcher, defaultOrigin = { testDestination })
                advanceUntilIdle()
                assertEquals(JourneyDraft(origin = testDestination), model.state.value.draft)

                model.usePreset(::preset)
                advanceUntilIdle()
                assertTrue(model.state.value.planning is PlanningState.Ready)
                model.newJourney()
                advanceUntilIdle()
                assertEquals(JourneyUiState(JourneyDraft(origin = testDestination)), model.state.value)
            } finally {
                host.pause().stop().destroy()
                Dispatchers.resetMain()
            }
        }

    @Test
    fun slotOutsideTheDisplayZoneRangeHasNoLocalTime() {
        val latestSaved = LocalDateTime.MAX.toInstant(ZoneOffset.MAX).atZone(ZoneOffset.UTC)
        assertEquals(latestSaved.plusHours(18), departureSlotLocalTime(latestSaved, 36))
        assertNull(departureSlotLocalTime(latestSaved, 37))
    }

    private fun assertLatestDeparturePreview(
        initial: PlanningState.Ready,
        preview: PlanningState.Ready,
        checkpointId: Long,
    ) {
        val offset = Duration.ofHours(24)
        assertSame(initial.plan, preview.plan)
        assertEquals(checkpointId, preview.selectedCheckpointId)
        assertEquals(testDeparture.plus(offset), preview.evaluation.departure)
        assertEquals(
            initial.evaluation.checkpoints
                .last()
                .assessed.checkpoint.arrival
                .plus(offset),
            preview.evaluation.checkpoints
                .last()
                .assessed.checkpoint.arrival,
        )
        assertNull(preview.departure.announcement)
    }

    private fun JourneyViewModel.ready(): PlanningState.Ready = state.value.planning as PlanningState.Ready

    private fun assertRestored(
        original: JourneyDraft,
        restored: JourneyViewModel,
        departure: Instant,
    ) {
        val draft = restored.state.value.draft
        assertEquals(original.origin, draft.origin)
        assertEquals(original.destination, draft.destination)
        assertEquals(listOf(SecondStop, testStop), draft.stops.map { it.place })
        assertEquals(listOf("15", "0"), draft.stops.map { it.minutes })
        assertEquals(departure, draft.departure)
        assertNull(restored.search.state.value)
    }

    /** A new activity restored from [saved], as after process death; the model it builds has settled. */
    private fun TestScope.recreate(
        saved: Bundle,
        build: (ComponentActivity) -> JourneyViewModel,
    ): JourneyViewModel {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup(parcelRoundTrip(saved))
        val model = build(activity.get())
        advanceUntilIdle()
        activity.pause().stop().destroy()
        return model
    }

    private fun TestScope.selectStop(
        model: JourneyViewModel,
        id: Int,
        place: Place,
    ) {
        model.search.open(PlaceSlot.Stop(id))
        model.search.query(place.name, "en", immediate = true)
        runCurrent()
        model.choosePlace(place)
    }

    private fun viewModel(
        activity: ComponentActivity,
        repository: RouteRepository,
        clock: Clock = TestClock,
        dispatcher: CoroutineDispatcher = Dispatchers.Default,
        mapTiming: JourneyMapTiming = JourneyMapTiming { awaitDraw -> awaitDraw() },
        defaultOrigin: suspend () -> Place? = { null },
    ): JourneyViewModel {
        val factory =
            viewModelFactory {
                initializer {
                    JourneyViewModel(
                        createSavedStateHandle(),
                        TestPlaceSearch,
                        repository,
                        FakeTripLibrary(),
                        clock,
                        dispatcher,
                        mapTiming,
                        defaultOrigin = defaultOrigin,
                    )
                }
            }
        return ViewModelProvider(activity, factory)[JourneyViewModel::class.java]
    }
}

private val SecondStop = testStop.copy(name = "Second stop", coordinates = Coordinates.of(1.0, 1.0))
private val TestClock = Clock.fixed(testDeparture, ZoneOffset.UTC)

private fun preset(departure: Instant): JourneyInputs =
    JourneyInputs(testOrigin.coordinates, testDestination.coordinates, emptyList(), departure, ZoneOffset.UTC)

private object TestPlaceSearch : PlaceSearchRepository {
    override suspend fun search(
        query: String,
        limit: Int,
        language: String?,
        near: Coordinates?,
    ): DomainResult.Success<List<Place>> = DomainResult.Success(listOf(testStop, SecondStop).filter { it.name == query })
}

private fun fixturePlanner(
    dispatcher: CoroutineDispatcher,
    onRoute: () -> Unit = {},
    onForecast: () -> Unit = {},
    onSample: () -> Unit = {},
): RouteRepository =
    PlanningRouteRepository(
        RouteProvider { points ->
            onRoute()
            val route =
                Route.create(
                    points.zipWithNext { start, end ->
                        RouteLeg(listOf(start, end), legMeters = 3600.0, legSeconds = 120.0)
                    },
                ) as DomainResult.Success
            DomainResult.Success(ProvidedRoute(route.value, points, RouteSource.DEMO_FIXTURE))
        },
        object : RouteForecastRepository {
            override suspend fun load(checkpoints: List<TimedCheckpoint>): DomainResult.Success<List<CheckpointForecast>> {
                onForecast()
                return DomainResult.Success(checkpoints.map { MissingForecast(onSample) })
            }
        },
        TestClock,
        dispatcher,
    )

private class MissingForecast(
    private val onSample: () -> Unit,
) : CheckpointForecast {
    override val source = WeatherSource.OpenMeteo
    override val retrievedAt = null
    override val expiresAt = null
    override val refreshError = null

    override fun sample(arrival: Instant): Nothing? {
        onSample()
        return null
    }
}

private class MutableJourneyClock(
    var time: Instant,
) : Clock() {
    override fun instant(): Instant = time

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = Clock.fixed(time, zone)
}
