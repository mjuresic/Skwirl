package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.hazard.HazardField
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.route.ProvidedRoute
import com.mobile.skwirl.core.domain.route.Route
import com.mobile.skwirl.core.domain.route.RouteError
import com.mobile.skwirl.core.domain.route.RouteLeg
import com.mobile.skwirl.core.domain.route.RoutePoint
import com.mobile.skwirl.core.domain.route.RouteProvider
import com.mobile.skwirl.core.domain.route.RouteProviderError
import com.mobile.skwirl.core.domain.route.RouteSource
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Centimetres
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Metres
import com.mobile.skwirl.core.domain.weather.Millimetres
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class RouteRepositoryTest {
    @Test
    fun `one plan loads once and replay preserves dwell without network`() =
        runTest {
            var routeCalls = 0
            var forecastCalls = 0
            val stops = mutableListOf(JourneyStop(stop, Duration.ofMinutes(10)))
            val inputs = JourneyInputs(origin, destination, stops, departure, ZoneOffset.UTC)
            stops.clear()
            val repository =
                PlanningRouteRepository(
                    routeProvider =
                        RouteProvider { points ->
                            routeCalls++
                            assertEquals(listOf(origin, stop, destination), points)
                            DomainResult.Success(providedRoute)
                        },
                    forecastRepository =
                        forecastRepository { checkpoints ->
                            forecastCalls++
                            assertEquals(departure.plusSeconds(1_200), checkpoints.last().arrival)
                            listOf(forecast(coverageEnd = departure.plusSeconds(5_400)), forecast(), forecast())
                        },
                    clock = clock,
                    dispatcher = StandardTestDispatcher(testScheduler),
                )

            val plan = repository.plan(inputs).success()
            val initialStop =
                plan.initialEvaluation.checkpoints[1]
                    .assessed.checkpoint
            assertEquals(departure.plusSeconds(300), initialStop.arrival)
            assertEquals(departure.plusSeconds(900), initialStop.departure)
            assertEquals(RouteSource.DEMO_FIXTURE, plan.providedRoute.source)
            for (shift in listOf(3_600L, 7_200L)) {
                val adjusted = plan.evaluate(departure.plusSeconds(shift), departure.plusSeconds(shift)).success()
                val stop = adjusted.checkpoints[1].assessed.checkpoint
                val destination =
                    adjusted.checkpoints
                        .last()
                        .assessed.checkpoint
                assertEquals(departure.plusSeconds(shift + 900), stop.departure)
                assertEquals(departure.plusSeconds(shift + 1_200), destination.arrival)
                assertTrue(adjusted.checkpoints.first().isStaleAt(adjusted.evaluatedAt))
            }
            val beyond = plan.evaluate(departure.plusSeconds(7_200), departure).success()
            val uncoveredOrigin =
                beyond.checkpoints
                    .first()
                    .assessed.assessment
            assertEquals(Severity.UNKNOWN, uncoveredOrigin.severity)
            assertEquals(CheckpointError.TimeOutOfRange, plan.evaluate(Instant.MAX, departure).errorOrNull())
            assertEquals(1, routeCalls)
            assertEquals(1, forecastCalls)
            assertFalse(
                plan.initialEvaluation.checkpoints
                    .first()
                    .isStaleAt(plan.initialEvaluation.evaluatedAt),
            )
        }

    @Test
    fun `adjacent hazards and missing hours survive offline evaluation`() =
        runTest {
            val adjacent = benign.copy(time = departure.plusSeconds(3_600), windGusts = KmPerHour.orNull(90.0), visibility = null)
            val repository =
                PlanningRouteRepository(
                    RouteProvider { DomainResult.Success(providedRoute) },
                    forecastRepository {
                        listOf(
                            forecast(RouteWeatherSample(benign, listOf(benign, adjacent))),
                            forecast(refreshError = WeatherError.Network(), sample = null),
                            forecast(),
                        )
                    },
                    clock,
                    StandardTestDispatcher(testScheduler),
                )

            val evaluation = repository.plan(inputs).success().initialEvaluation
            val (elevated, unknown, complete) = evaluation.checkpoints
            assertEquals(Severity.HIGH, elevated.assessed.assessment.severity)
            assertEquals(adjacent.time, elevated.assessed.assessment.hour)
            assertEquals(setOf(HazardField.VISIBILITY), elevated.assessed.assessment.missingFields)
            assertEquals(listOf(benign, adjacent), elevated.weather?.hazardHours)
            assertEquals(Severity.UNKNOWN, unknown.assessed.assessment.severity)
            assertEquals(HazardField.entries.toSet(), unknown.assessed.assessment.missingFields)
            assertEquals(WeatherError.Network(), unknown.refreshError)
            assertEquals(WeatherSource.OpenMeteo, unknown.assessed.assessment.source)
            assertNull(unknown.weather)
            assertEquals(Severity.LOW, complete.assessed.assessment.severity)
            assertEquals(listOf(Severity.HIGH, Severity.UNKNOWN, Severity.LOW), evaluation.zones.map { it.severity })
        }

    @Test
    fun `typed routing failures short circuit forecast loading`() =
        runTest {
            val failure = RouteProviderError.RateLimited(Duration.ofMinutes(1))
            val repository =
                PlanningRouteRepository(
                    RouteProvider { DomainResult.Failure(failure) },
                    forecastRepository { error("Unexpected forecast load") },
                    clock,
                    StandardTestDispatcher(testScheduler),
                )

            assertEquals(JourneyPlanError.Routing(failure), repository.plan(inputs).errorOrNull())
        }

    @Test
    fun `forecast failures remain typed and cancellation propagates`() =
        runTest {
            val provider = RouteProvider { DomainResult.Success(providedRoute) }
            val dispatcher = StandardTestDispatcher(testScheduler)
            val failedForecasts =
                object : RouteForecastRepository {
                    override suspend fun load(checkpoints: List<TimedCheckpoint>) = DomainResult.Failure(CheckpointError.TimeOutOfRange)
                }
            val failed = PlanningRouteRepository(provider, failedForecasts, clock, dispatcher)
            assertEquals(JourneyPlanError.Checkpoints(CheckpointError.TimeOutOfRange), failed.plan(inputs).errorOrNull())

            val cancelled = PlanningRouteRepository(provider, forecastRepository { throw CancellationException() }, clock, dispatcher)
            assertTrue(runCatching { cancelled.plan(inputs) }.exceptionOrNull() is CancellationException)
        }

    private fun forecastRepository(load: (List<TimedCheckpoint>) -> List<CheckpointForecast>): RouteForecastRepository =
        object : RouteForecastRepository {
            override suspend fun load(checkpoints: List<TimedCheckpoint>) = DomainResult.Success(load(checkpoints))
        }

    private fun forecast(
        sample: RouteWeatherSample? = RouteWeatherSample(benign, listOf(benign)),
        refreshError: WeatherError? = null,
        coverageEnd: Instant = Instant.MAX,
    ): CheckpointForecast =
        object : CheckpointForecast {
            override val source = WeatherSource.OpenMeteo
            override val retrievedAt = departure.minusSeconds(300)
            override val expiresAt = departure.plusSeconds(1_800)
            override val refreshError = refreshError

            override fun sample(arrival: Instant) = sample?.takeIf { arrival <= coverageEnd }
        }

    private fun <T> DomainResult<T, *>.success(): T = requireNotNull(getOrNull())

    private companion object {
        val departure: Instant = Instant.parse("2026-03-29T00:00:00Z")
        val clock: Clock = Clock.fixed(departure, ZoneOffset.UTC)
        val origin = RoutePoint.of(0.0, 0.0)
        val stop = RoutePoint.of(0.1, 0.1)
        val destination = RoutePoint.of(0.2, 0.2)
        val inputs = JourneyInputs(origin, destination, listOf(JourneyStop(stop, Duration.ZERO)), departure, ZoneOffset.UTC)
        val providedRoute =
            ProvidedRoute(
                Route
                    .create(
                        listOf(
                            RouteLeg(listOf(origin, stop), listOf(10_000.0), listOf(300.0)),
                            RouteLeg(listOf(stop, destination), listOf(10_000.0), listOf(300.0)),
                        ),
                    ).successInFixture(),
                listOf(origin, stop, destination),
                RouteSource.DEMO_FIXTURE,
            )
        val benign =
            HourlyForecast(
                time = departure,
                temperature = Celsius.orNull(12.0),
                precipitationProbability = null,
                precipitation = Millimetres.orNull(0.0),
                rain = Millimetres.orNull(0.0),
                snowfall = Centimetres.orNull(0.0),
                visibility = Metres.orNull(5_000.0),
                windSpeed = null,
                windGusts = KmPerHour.orNull(0.0),
                condition = WeatherCondition.fromWmoCode(0),
            )

        fun DomainResult<Route, RouteError>.successInFixture(): Route = requireNotNull(getOrNull())
    }
}
