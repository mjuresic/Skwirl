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
import com.mobile.skwirl.core.domain.journey.ProvidedRoute
import com.mobile.skwirl.core.domain.journey.Route
import com.mobile.skwirl.core.domain.journey.RouteForecastRepository
import com.mobile.skwirl.core.domain.journey.RouteLeg
import com.mobile.skwirl.core.domain.journey.RouteProvider
import com.mobile.skwirl.core.domain.journey.RouteProviderError
import com.mobile.skwirl.core.domain.journey.RouteRepository
import com.mobile.skwirl.core.domain.journey.RouteSource
import com.mobile.skwirl.core.domain.journey.TimedCheckpoint
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherSource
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
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class JourneyViewModelTest {
    @Test
    fun restoresInputsThroughNewActivityAndViewModelWithoutReplayingPlan() =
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
                    assertEquals(1, calls)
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
                    viewModel(host.get()) {
                        calls++
                        DomainResult.Failure(error)
                    }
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
        assertEquals(PlanningState.Idle, restored.state.value.planning)
        assertNull(restored.search.state.value)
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
    ): JourneyViewModel {
        val factory =
            viewModelFactory {
                initializer { JourneyViewModel(createSavedStateHandle(), TestPlaceSearch, repository, TestClock) }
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
    ): DomainResult.Success<List<Place>> = DomainResult.Success(listOf(testStop, SecondStop).filter { it.name == query })
}

private fun fixturePlanner(dispatcher: CoroutineDispatcher): RouteRepository =
    PlanningRouteRepository(
        RouteProvider { points ->
            val route =
                Route.create(
                    points.zipWithNext { start, end ->
                        RouteLeg(listOf(start, end), legMeters = 3600.0, legSeconds = 120.0)
                    },
                ) as DomainResult.Success
            DomainResult.Success(ProvidedRoute(route.value, points, RouteSource.DEMO_FIXTURE))
        },
        object : RouteForecastRepository {
            override suspend fun load(checkpoints: List<TimedCheckpoint>) = DomainResult.Success(checkpoints.map { MissingForecast })
        },
        TestClock,
        dispatcher,
    )

private object MissingForecast : CheckpointForecast {
    override val source = WeatherSource.OpenMeteo
    override val retrievedAt = null
    override val expiresAt = null
    override val refreshError = null

    override fun sample(arrival: Instant): Nothing? = null
}
