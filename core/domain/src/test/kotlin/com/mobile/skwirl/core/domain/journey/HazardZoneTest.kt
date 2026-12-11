package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.hazard.HazardAssessment
import com.mobile.skwirl.core.domain.hazard.HazardField
import com.mobile.skwirl.core.domain.hazard.HazardKind
import com.mobile.skwirl.core.domain.hazard.HazardReason
import com.mobile.skwirl.core.domain.hazard.RiskProfile
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.route.RoutePoint
import com.mobile.skwirl.core.domain.route.RoutePosition
import com.mobile.skwirl.core.domain.weather.WeatherSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class HazardZoneTest {
    private fun sample(
        index: Int,
        severity: Severity,
        shift: Long = 0,
    ): AssessedCheckpoint {
        val arrival = Instant.EPOCH.plusSeconds(shift + index * 10L)
        val position = RoutePosition(requireNotNull(RoutePoint.create(0.0, 0.0).getOrNull()), index * 20.0, index * 8.0)
        val checkpoint = TimedCheckpoint(position, arrival, arrival.plusSeconds(2), ZoneOffset.UTC, false, null)
        val missing = if (severity == Severity.UNKNOWN) setOf(HazardField.GUST) else emptySet()
        return AssessedCheckpoint(
            checkpoint,
            HazardAssessment(RiskProfile.V1, WeatherSource.OpenMeteo, arrival, severity, emptyList(), missing),
        )
    }

    @Test
    fun exhaustiveFourCheckpointRoutesPreserveRunsBoundsCoverageAndStableIds() {
        // All 4^4 severity sequences, enumerated flat to keep the test shallow.
        val all = Severity.entries
        val sequences =
            all.flatMap { a -> all.flatMap { b -> all.flatMap { c -> all.map { d -> listOf(a, b, c, d) } } } }
        sequences.forEach(::verifyRoute)
    }

    private fun verifyRoute(severities: List<Severity>) {
        val samples = severities.mapIndexed { i, severity -> sample(i, severity) }
        val zones = mergeHazardZones(samples)
        val expected = severities.filterIndexed { i, severity -> i == 0 || severity != severities[i - 1] }
        assertEquals(expected, zones.map { it.severity })
        assertEquals(samples, zones.flatMap { it.evidence })
        assertEquals(0.0, zones.first().startDistanceMeters, 0.0)
        assertEquals(
            samples
                .last()
                .checkpoint.position.distanceMeters,
            zones.last().endDistanceMeters,
            0.0,
        )
        assertEquals(samples.first().checkpoint.arrival, zones.first().startTime)
        assertEquals(samples.last().checkpoint.departure, zones.last().endTime)
        zones.zipWithNext().forEach { (left, right) ->
            val index = samples.indexOf(right.evidence.first())
            assertEquals(index * 20.0 - 10.0, left.endDistanceMeters, 0.0)
            assertEquals(Instant.EPOCH.plusSeconds(index * 10L - 4), left.endTime)
            assertEquals(left.endDistanceMeters, right.startDistanceMeters, 0.0)
            assertEquals(left.endTime, right.startTime)
        }
        assertEquals(zones.size, zones.distinctBy { it.id }.size)
        val shifted = severities.mapIndexed { i, severity -> sample(i, severity, 60) }
        assertEquals(zones.map { it.id }, mergeHazardZones(shifted).map { it.id })
    }

    @Test
    fun emptyAndSingleCheckpoint() {
        assertTrue(mergeHazardZones(emptyList()).isEmpty())
        verifyRoute(listOf(Severity.UNKNOWN))
    }

    @Test
    fun mergedReasonsUseStrongestPerKindInProfileOrderAndRetainMissingFields() {
        val gust = HazardReason(HazardKind.WIND_GUST, Severity.HIGH)
        val rain = HazardReason(HazardKind.RAIN, Severity.HIGH)
        val first = sample(0, Severity.HIGH)
        val second = sample(1, Severity.HIGH)
        val zone =
            mergeHazardZones(
                listOf(
                    first.copy(assessment = first.assessment.copy(reasons = listOf(rain, gust.copy(severity = Severity.CAUTION)))),
                    second.copy(assessment = second.assessment.copy(reasons = listOf(gust), missingFields = setOf(HazardField.CONDITION))),
                ),
            ).single()
        assertEquals(listOf(gust, rain), zone.reasons)
        assertEquals(setOf(HazardField.CONDITION), zone.missingFields)
    }
}
