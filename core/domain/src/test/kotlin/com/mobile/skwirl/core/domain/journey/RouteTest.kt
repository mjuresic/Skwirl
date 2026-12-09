package com.mobile.skwirl.core.domain.journey

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RouteTest {
    private fun point(lon: Double) = RoutePoint.of(latitude = 0.0, longitude = lon)

    private val annotated =
        RouteLeg(
            points = listOf(point(0.0), point(1.0), point(4.0)),
            segmentMeters = listOf(20.0, 80.0),
            segmentSeconds = listOf(8.0, 2.0),
        )

    private fun route(vararg legs: RouteLeg) = Route.create(legs.toList()).getOrNull()!!

    @Test
    fun annotationsSetIndependentDistanceAndTimeScalesAcrossLegs() {
        val next = RouteLeg(listOf(point(4.0), point(3.0)), listOf(50.0), listOf(40.0))
        val route = route(annotated, next)
        assertFalse(route.degradedEta)
        assertEquals(listOf(2, 3), route.legEndIndices)
        assertEquals(4, route.vertices.size)
        assertEquals(RoutePosition(point(2.5), 60.0, 9.0), route.atDriveSeconds(9.0))
        assertEquals(RoutePosition(point(3.5), 125.0, 30.0), route.atDistanceMeters(125.0))
        assertEquals(RoutePosition(point(0.0), 0.0, 0.0), route.atDriveSeconds(0.0))
        assertEquals(RoutePosition(point(3.0), 150.0, 50.0), route.atDistanceMeters(150.0))
        for (vertex in route.vertices) {
            assertEquals(vertex, route.atDistanceMeters(vertex.distanceMeters))
            assertEquals(vertex, route.atDriveSeconds(vertex.driveSeconds))
        }
    }

    @Test
    fun fallbackPreservesLegTotalsAndAvailableAnnotations() {
        val leg = annotated.copy(segmentMeters = null, segmentSeconds = null, legMeters = 200.0, legSeconds = 12.0)
        val route = route(leg)
        assertTrue(route.degradedEta)
        assertEquals(50.0, route.vertices[1].distanceMeters, 1e-10)
        assertEquals(3.0, route.vertices[1].driveSeconds, 1e-10)
        assertEquals(200.0, route.totalMeters, 1e-10)
        assertEquals(12.0, route.totalDriveSeconds, 1e-10)
        val byRoad = route(leg.copy(segmentMeters = annotated.segmentMeters))
        assertTrue(byRoad.degradedEta)
        assertEquals(2.4, byRoad.vertices[1].driveSeconds, 1e-10)
        val withTimes = route(leg.copy(segmentSeconds = annotated.segmentSeconds))
        assertTrue(withTimes.degradedEta)
        assertEquals(8.0, withTimes.vertices[1].driveSeconds, 0.0)
    }

    @Test
    fun dateLineUsesShortArcAndRetainsLatitudeLongitudeOrder() {
        val points = listOf(RoutePoint.of(10.0, 179.0), RoutePoint.of(12.0, -179.0))
        val route = route(RouteLeg(points, legMeters = 15.0, legSeconds = 4.0))
        val reverse = route(RouteLeg(points.reversed(), legMeters = 15.0, legSeconds = 4.0))
        assertEquals(-179.5, route.atDriveSeconds(3.0).point.longitude, 0.0)
        assertEquals(179.5, reverse.atDriveSeconds(3.0).point.longitude, 0.0)
        val middle = route.atDistanceMeters(7.5)
        assertEquals(11.0, middle.point.latitude, 0.0)
        assertEquals(180.0, kotlin.math.abs(middle.point.longitude), 0.0)
        assertEquals(2.0, middle.driveSeconds, 0.0)
        assertEquals(points.last(), route.atDriveSeconds(4.0).point)
    }

    @Test
    fun rejectsMalformedGeometryAndAnnotations() {
        fun error(leg: RouteLeg) = Route.create(listOf(leg)).errorOrNull()
        assertTrue(Route.create(emptyList()).errorOrNull() is RouteError.EmptyRoute)
        assertTrue(error(annotated.copy(points = listOf(point(0.0)))) is RouteError.ShortLeg)
        assertTrue(error(annotated.copy(segmentMeters = emptyList())) is RouteError.CountMismatch)
        assertTrue(error(annotated.copy(segmentSeconds = listOf(2.0))) is RouteError.CountMismatch)
        assertTrue(error(annotated.copy(points = listOf(point(-180.0), point(180.0), point(1.0)))) is RouteError.RepeatedPoint)
        assertTrue(error(annotated.copy(points = List(3) { point(0.0) })) is RouteError.RepeatedPoint)
        assertTrue(Route.create(listOf(annotated, annotated)).errorOrNull() is RouteError.DisconnectedLeg)
        assertTrue(error(annotated.copy(segmentMeters = null)) is RouteError.InvalidMetric)
        for (value in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertEquals(
                RouteError.InvalidMetric(0, RouteMetric.METERS, null),
                error(annotated.copy(segmentMeters = null, legMeters = value)),
            )
            assertEquals(
                RouteError.InvalidMetric(0, RouteMetric.SECONDS, null),
                error(annotated.copy(segmentSeconds = null, legSeconds = value)),
            )
            assertTrue(error(annotated.copy(segmentMeters = listOf(value, 1.0))) is RouteError.InvalidMetric)
            assertTrue(error(annotated.copy(segmentSeconds = listOf(1.0, value))) is RouteError.InvalidMetric)
        }
        assertTrue(RoutePoint.create(91.0, 0.0).isFailure)
        assertTrue(RoutePoint.create(0.0, Double.NaN).isFailure)
    }

    @Test
    fun tinySegmentsAcrossDateLineRetainTheirShareOfProviderTotals() {
        val below = Math.nextDown(180.0)
        val points = listOf(point(below), point(-below), point(Math.nextUp(-below)))
        val route = route(RouteLeg(points, legMeters = 21.0, legSeconds = 15.0))
        assertEquals(14.0, route.vertices[1].distanceMeters, 1e-10)
        assertEquals(10.0, route.vertices[1].driveSeconds, 1e-10)
        assertEquals(points.last(), route.atDistanceMeters(21.0).point)
        assertEquals(points.last(), route.atDriveSeconds(15.0).point)
    }

    @Test
    fun rejectsCumulativeOverflowOrLostIncrementAtTheOffendingSegment() {
        for (next in listOf(1.0, Double.MAX_VALUE)) {
            val leg = annotated.copy(segmentMeters = listOf(Double.MAX_VALUE, next))
            for (input in listOf(leg, leg.copy(segmentSeconds = null, legSeconds = 10.0))) {
                assertEquals(RouteError.InvalidMetric(0, RouteMetric.METERS, 1), Route.create(listOf(input)).errorOrNull())
            }
        }
    }

    @Test
    fun legalLoopAndSharedLegBoundarySurviveInputMutation() {
        val points = mutableListOf(point(0.0), point(1.0), point(0.0))
        val leg = annotated.copy(points = points)
        val indexed = route(leg, leg)
        points.clear()
        assertEquals(listOf(2, 4), indexed.legEndIndices)
        assertEquals(200.0, indexed.totalMeters, 0.0)
        assertEquals(point(0.0), indexed.atDistanceMeters(-0.0).point)
    }

    @Test
    fun finiteQueriesMustBeOnRoute() {
        val route = route(annotated)
        for (value in listOf(-0.1, 100.1, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { route.atDistanceMeters(value) }
        }
        assertThrows(IllegalArgumentException::class.java) { route.atDriveSeconds(10.0001) }
    }

    @Test
    fun largeDeterministicRouteHasIncreasingPrefixesAndInvertibleLookups() {
        val random = Random(310)
        val count = 100_000
        val points = List(count + 1) { point(it * 0.00001) }
        val meters = List(count) { random.nextDouble(1.0, 200.0) }
        val seconds = List(count) { random.nextDouble(0.1, 20.0) }
        val started = System.nanoTime()
        val route = route(RouteLeg(points, meters, seconds))
        for (i in 1..count) {
            val previous = route.vertices[i - 1]
            val current = route.vertices[i]
            assertEquals(meters[i - 1], current.distanceMeters - previous.distanceMeters, 1e-8)
            assertEquals(seconds[i - 1], current.driveSeconds - previous.driveSeconds, 1e-9)
        }
        repeat(5000) {
            val distance = random.nextDouble(route.totalMeters)
            val sample = route.atDistanceMeters(distance)
            val inverse = route.atDriveSeconds(sample.driveSeconds)
            assertEquals(distance, inverse.distanceMeters, 1e-6)
            assertEquals(sample.point.longitude, inverse.point.longitude, 1e-10)
        }
        println("100k segment build, prefix checks and 5k inverse pairs in ${(System.nanoTime() - started) / 1_000_000} ms")
    }
}
