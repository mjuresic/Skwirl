package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.route.ProvidedRoute
import com.mobile.skwirl.core.domain.route.Route
import com.mobile.skwirl.core.domain.route.RouteLeg
import com.mobile.skwirl.core.domain.route.RoutePoint
import com.mobile.skwirl.core.domain.route.RouteProvider
import com.mobile.skwirl.core.domain.route.RouteSource
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Centimetres
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Metres
import com.mobile.skwirl.core.domain.weather.Millimetres
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherSource
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class DepartureSlotsTest {
    @Test
    fun `all slots replay one preload with elapsed offsets dwell and coverage`() =
        runTest {
            val anchor = Instant.parse("2026-03-28T22:40:00.123Z")
            val observed = anchor.plusSeconds(60)
            val fixture = SlotFixture(anchor)
            val plan = fixture.plan(this)
            val all = plan.evaluateAllDepartureSlots(observed)
            assertEquals(49, all.size)
            all.forEachIndexed { index, result ->
                val expected = anchor.plusSeconds(1_800L * index)
                val evaluation = requireNotNull(result.getOrNull())
                assertEquals(result, plan.evaluateDepartureSlot(index, observed))
                assertEquals(expected, evaluation.departure)
                assertEquals(observed, evaluation.evaluatedAt)
                val (origin, stop, end) = evaluation.checkpoints.map { it.assessed.checkpoint }
                assertEquals(expected, origin.arrival)
                assertEquals(expected.plusSeconds(900), stop.arrival)
                assertEquals(expected.plusSeconds(1_500), stop.departure)
                assertEquals(expected.plusSeconds(2_400), end.arrival)
                assertEquals(if (index <= 2) Severity.HIGH else Severity.UNKNOWN, evaluation.zones.first().severity)
            }
            assertEquals(1, fixture.routeCalls)
            assertEquals(1, fixture.forecastCalls)
            assertEquals(3L * (1 + 49 + 49), fixture.samples)
        }

    @Test
    fun `spring gap and autumn overlap retain local dates and offsets`() =
        runTest {
            suspend fun localTimes(anchor: String) =
                SlotFixture(Instant.parse(anchor)).plan(this).evaluateAllDepartureSlots(Instant.EPOCH).map {
                    requireNotNull(it.getOrNull())
                        .checkpoints
                        .first()
                        .assessed.checkpoint.localArrival
                        .toOffsetDateTime()
                        .toString()
                }
            val spring = localTimes("2026-03-29T00:30:00Z")
            assertEquals("2026-03-29T03:00+02:00", spring[1])
            assertEquals("2026-03-30T02:30+02:00", spring.last())
            val autumn = localTimes("2026-10-25T00:30:00Z")
            assertEquals("2026-10-25T02:30+02:00", autumn.first())
            assertEquals("2026-10-25T02:30+01:00", autumn[2])
            assertEquals("2026-10-26T01:30+01:00", autumn.last())
        }

    @Test
    fun `invalid indices and unrepresentable local dates retain typed errors`() =
        runTest {
            val anchor = Instant.parse("+999999999-12-31T22:00:00Z")
            val plan = SlotFixture(anchor, zone = ZoneOffset.UTC).plan(this)
            for (index in listOf(-1, 49)) {
                assertEquals(DepartureSlotError.InvalidIndex(index), plan.evaluateDepartureSlot(index, anchor).errorOrNull())
            }
            val slots = plan.evaluateAllDepartureSlots(anchor)
            assertTrue(slots[2].isSuccess)
            assertEquals(DepartureSlotError.Checkpoints(CheckpointError.TimeOutOfRange), slots[3].errorOrNull())
        }

    @Test
    fun `report warmed single slot p95 for 100 covered checkpoints`() =
        runTest {
            val anchor = Instant.parse("2026-04-02T08:00:00Z")
            val plan = SlotFixture(anchor, intervalsAfterStop = 98, coverageEnd = Instant.MAX).plan(this)
            assertEquals(100, plan.initialEvaluation.checkpoints.size)

            fun evaluate(iteration: Int) = requireNotNull(plan.evaluateDepartureSlot(iteration % 49, anchor).getOrNull())
            repeat(196) { evaluate(it) }
            val nanos =
                LongArray(490) {
                    val start = System.nanoTime()
                    val result = evaluate(it)
                    val elapsed = System.nanoTime() - start
                    assertEquals(100, result.checkpoints.size)
                    elapsed
                }.sorted()
            // Nearest rank: ceil(0.95 * 490) = 466, one-based.
            println(
                "Single-slot p95=" + nanos[465] / 1e6 + " ms (100 checkpoints, 196 warmups, 490 measurements), " +
                    listOf("java.runtime.version", "java.vm.name", "os.name", "os.version", "os.arch")
                        .joinToString { System.getProperty(it) },
            )
        }
}

private class SlotFixture(
    val anchor: Instant,
    val intervalsAfterStop: Int = 1,
    val zone: ZoneId = ZoneId.of("Europe/Zagreb"),
    val coverageEnd: Instant = anchor.plusSeconds(3_600),
) {
    var routeCalls = 0
    var forecastCalls = 0
    var samples = 0L

    suspend fun plan(scope: TestScope): JourneyPlan {
        val points = listOf(RoutePoint.of(0.0, 0.0), RoutePoint.of(0.0, 1.0), RoutePoint.of(0.0, 2.0))
        val legs =
            points.zipWithNext().mapIndexed { index, pair ->
                val intervals = if (index == 0) 1 else intervalsAfterStop
                RouteLeg(pair.toList(), listOf(1_000.0 * intervals), listOf(900.0 * intervals))
            }
        val provided = ProvidedRoute(requireNotNull(Route.create(legs).getOrNull()), points, RouteSource.DEMO_FIXTURE)
        val inputs = JourneyInputs(points[0], points[2], listOf(JourneyStop(points[1], Duration.ofMinutes(10))), anchor, zone)
        val forecasts =
            object : RouteForecastRepository {
                override suspend fun load(checkpoints: List<TimedCheckpoint>): DomainResult<List<CheckpointForecast>, CheckpointError> {
                    forecastCalls++
                    return DomainResult.Success(checkpoints.map { forecast })
                }
            }
        val repository =
            PlanningRouteRepository(
                RouteProvider {
                    routeCalls++
                    DomainResult.Success(provided)
                },
                forecasts,
                Clock.fixed(anchor, zone),
                StandardTestDispatcher(scope.testScheduler),
            )
        return requireNotNull(repository.plan(inputs).getOrNull())
    }

    private val weather =
        HourlyForecast(
            time = anchor,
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
    private val sample = RouteWeatherSample(weather, listOf(weather, weather.copy(windGusts = KmPerHour.orNull(90.0))))
    private val forecast =
        object : CheckpointForecast {
            override val source = WeatherSource.OpenMeteo
            override val retrievedAt = anchor
            override val expiresAt = coverageEnd
            override val refreshError = null

            override fun sample(arrival: Instant): RouteWeatherSample? {
                samples++
                return sample.takeIf { arrival <= coverageEnd }
            }
        }
}
