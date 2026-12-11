package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.route.Route
import com.mobile.skwirl.core.domain.route.RouteLeg
import com.mobile.skwirl.core.domain.route.RoutePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.random.Random

class CheckpointSamplerTest {
    private val start = Instant.parse("2026-03-29T00:55:00Z")
    private val sampler = CheckpointSampler(Clock.fixed(start, ZoneOffset.UTC))
    private val zagreb = ZoneId.of("Europe/Zagreb")

    private fun leg(
        index: Int,
        meters: Double,
        seconds: Double,
    ) = RouteLeg(
        listOf(RoutePoint.of(0.0, index.toDouble()), RoutePoint.of(0.0, index + 1.0)),
        listOf(meters),
        listOf(seconds),
    )

    private fun route(vararg legs: RouteLeg) = Route.create(legs.toList()).getOrNull()!!

    @Test
    fun samplesBelowAtAndAboveEitherThreshold() {
        for (delta in -1..1) {
            for (leg in listOf(leg(0, 25_000.0 + delta, 100.0), leg(0, 100.0, 900.0 + delta))) {
                val checkpoints = sampler.sample(route(leg), zagreb).getOrNull()!!
                assertEquals(if (delta > 0) 3 else 2, checkpoints.size)
                assertFalse(checkpoints.last().degradedEta)
            }
        }
        val tiny = sampler.sample(route(leg(0, 0.1, 0.125)), zagreb).getOrNull()!!
        assertEquals(start.plusMillis(125), tiny.last().arrival)
    }

    @Test
    fun rejectsRoutesExceedingTheCheckpointBudget() {
        val route = route(leg(0, 25_000.0 * CheckpointSampler.MAX_CHECKPOINTS, 100.0))
        assertEquals(CheckpointError.TooManyCheckpoints, sampler.sample(route, zagreb).errorOrNull())
    }

    @Test
    fun rejectsAnInterpolatedCheckpointWithNoRepresentableTimeAdvance() {
        val route = route(leg(0, 100_000.0, Double.MIN_VALUE))
        assertEquals(CheckpointError.NoProgress, sampler.sample(route, zagreb).errorOrNull())
    }

    @Test
    fun timeThenDistanceWinsAcrossUnequalSegments() {
        val leg =
            RouteLeg(
                (0..2).map { RoutePoint.of(0.0, it.toDouble()) },
                listOf(10_000.0, 50_000.0),
                listOf(900.0, 100.0),
            )
        val checkpoints = sampler.sample(route(leg), zagreb).getOrNull()!!
        assertEquals(listOf(0.0, 10_000.0, 35_000.0, 60_000.0), checkpoints.map { it.position.distanceMeters })
        assertEquals(listOf(0L, 900L, 950L, 1000L).map(start::plusSeconds), checkpoints.map { it.arrival })
    }

    @Test
    fun waypointAtThresholdAppliesDwellOnceAfterArrival() {
        val route = route(leg(0, 25_000.0, 900.0), leg(1, 1.0, 60.0), leg(2, 1.0, 60.0))
        val stops = mapOf(0 to Duration.ofMinutes(10), 1 to Duration.ZERO)
        val checkpoints = sampler.sample(route, zagreb, stops).getOrNull()!!
        assertEquals(listOf(null, 0, 1, 2), checkpoints.map { it.completedLegIndex })
        assertEquals("2026-03-29T03:20+02:00", checkpoints[1].localDeparture.toOffsetDateTime().toString())
        assertEquals(listOf(0L, 900L, 1560L, 1620L).map(start::plusSeconds), checkpoints.map { it.arrival })
        assertEquals(listOf(0L, 1500L, 1560L, 1620L).map(start::plusSeconds), checkpoints.map { it.departure })
    }

    @Test
    fun elapsedTimeCrossesBothZagrebTransitionsAndMidnight() {
        val route = route(leg(0, 1.0, 600.0))
        val cases =
            mapOf(
                start to "2026-03-29T03:05+02:00",
                Instant.parse("2026-10-25T00:55:00Z") to "2026-10-25T02:05+01:00",
                Instant.parse("2026-12-01T22:55:00Z") to "2026-12-02T00:05+01:00",
            )
        for ((instant, localArrival) in cases) {
            val end = sampler.sample(route, zagreb, departure = instant).getOrNull()!!.last()
            assertEquals(instant.plusSeconds(600), end.arrival)
            assertEquals(localArrival, end.localArrival.toOffsetDateTime().toString())
        }
    }

    @Test
    fun validatesStopBoundsAndIntermediateLegIndices() {
        val route = route(leg(0, 1.0, 1.0), leg(1, 1.0, 1.0))
        val max = Duration.ofHours(24)
        for (duration in listOf(Duration.ZERO, Duration.ofNanos(1), max.minusNanos(1), max)) {
            assertTrue(sampler.sample(route, zagreb, mapOf(0 to duration)).isSuccess)
        }
        for (duration in listOf(Duration.ofNanos(-1), max.plusNanos(1))) {
            assertEquals(CheckpointError.InvalidStop(0), sampler.sample(route, zagreb, mapOf(0 to duration)).errorOrNull())
        }
        for (index in listOf(-1, 1)) {
            assertEquals(CheckpointError.InvalidStop(index), sampler.sample(route, zagreb, mapOf(index to Duration.ZERO)).errorOrNull())
        }
    }

    @Test
    fun rejectsArrivalOutsideTheDisplayCalendar() {
        val route = route(leg(0, 1.0, 600.0))
        val lastMinute = Instant.parse("+999999999-12-31T23:59:00Z")
        val result = sampler.sample(route, ZoneOffset.UTC, departure = lastMinute)
        assertEquals(CheckpointError.TimeOutOfRange, result.errorOrNull())
    }

    @Test
    fun longFallbackRouteHasOneHundredCheckpoints() {
        val route = CheckpointFixtures.hundredCheckpointRoute()
        val before = System.nanoTime()
        val checkpoints = sampler.sample(route, zagreb).getOrNull()!!
        println("100-checkpoint sampling took ${System.nanoTime() - before} ns")
        assertEquals(100, checkpoints.size)
        assertTrue(checkpoints.all { it.degradedEta })
        assertEquals(route.vertices.last(), checkpoints.last().position)
    }

    @Test
    fun seededRoutesAreDeterministicOrderedAndBoundedByBothCadences() {
        val random = Random(2026)
        repeat(100) {
            val route =
                Route
                    .create(
                        List(random.nextInt(1, 12)) { leg(it, random.nextDouble(1.0, 100_000.0), random.nextDouble(1.0, 5000.0)) },
                    ).getOrNull()!!
            val checkpoints = sampler.sample(route, zagreb).getOrNull()!!
            assertEquals(checkpoints, sampler.sample(route, zagreb).getOrNull())
            assertEquals(route.vertices.first(), checkpoints.first().position)
            assertEquals(route.vertices.last(), checkpoints.last().position)
            assertEquals(
                route.legEndIndices.map(route.vertices::get),
                checkpoints.filter { it.completedLegIndex != null }.map { it.position },
            )
            checkpoints.zipWithNext().forEach { (a, b) ->
                val distance = b.position.distanceMeters - a.position.distanceMeters
                assertTrue(distance > 0.0 && distance <= 25_000.000001)
                assertTrue(b.position.driveSeconds - a.position.driveSeconds <= 900.000001)
                assertTrue(b.arrival >= a.departure)
            }
        }
    }
}

internal object CheckpointFixtures {
    fun hundredCheckpointRoute(): Route =
        Route
            .create(
                listOf(RouteLeg(listOf(RoutePoint.of(0.0, 0.0), RoutePoint.of(0.0, 1.0)), legMeters = 2_475_000.0, legSeconds = 9900.0)),
            ).getOrNull()!!
}
