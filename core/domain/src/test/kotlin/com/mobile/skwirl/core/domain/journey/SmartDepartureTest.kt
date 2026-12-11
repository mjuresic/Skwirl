package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.hazard.HazardAssessment
import com.mobile.skwirl.core.domain.hazard.HazardField
import com.mobile.skwirl.core.domain.hazard.HazardKind
import com.mobile.skwirl.core.domain.hazard.HazardReason
import com.mobile.skwirl.core.domain.hazard.RiskProfile
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.route.RoutePoint
import com.mobile.skwirl.core.domain.route.RoutePosition
import com.mobile.skwirl.core.domain.weather.WeatherSource
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class SmartDepartureTest {
    @Test
    fun `coverage precedes severity and complete low beats unknown`() {
        val options =
            rankDepartureSlots(
                listOf(
                    slot(0, Severity.UNKNOWN),
                    slot(1, Severity.HIGH),
                    slot(2, Severity.LOW),
                    slot(3, Severity.LOW, expired = true),
                    slot(4, Severity.LOW, partial = true),
                ),
            )
        assertEquals(listOf(2, 1, 0, 3, 4), options.map { it.slot })
        assertEquals(Severity.UNKNOWN, options.last().highestSeverity)
    }

    @Test
    fun `peak severity then duration then distance then earliest departure decide ties`() {
        val options =
            rankDepartureSlots(
                listOf(
                    slot(0, Severity.HIGH, seconds = 30),
                    slot(1, Severity.CAUTION, seconds = 180, meters = 100.0),
                    slot(2, Severity.CAUTION, seconds = 60, meters = 400.0),
                    slot(3, Severity.CAUTION, seconds = 60, meters = 200.0),
                    slot(4, Severity.CAUTION, seconds = 60, meters = 200.0),
                ),
            )
        assertEquals(listOf(3, 4, 2, 1, 0), options.map { it.slot })
        assertEquals(listOf(HazardReason(HazardKind.RAIN, Severity.CAUTION)), options.first().reasons)
    }

    @Test
    fun `deadline includes arrival at exact instant and preserves original slot index`() {
        val failed = DomainResult.Failure(DepartureSlotError.InvalidIndex(0))
        val options = rankDepartureSlots(listOf(failed, slot(1, Severity.CAUTION), slot(2, Severity.LOW)))
        val deadline = options.last().arrival
        val available = recommendDeparture(options, deadline) as DepartureRecommendation.Available
        assertEquals(listOf(1), available.options.map { it.slot })
        assertEquals(DepartureRecommendation.NoFeasibleOption, recommendDeparture(options, deadline.minusNanos(1)))
        assertEquals(DepartureRecommendation.Unavailable, recommendDeparture(emptyList(), deadline))
    }

    @Test
    fun `unknown coverage gives no recommendation but a partial triggered hazard remains evidence`() {
        val unknown = rankDepartureSlots(listOf(slot(0, Severity.UNKNOWN), slot(1, Severity.LOW, expired = true)))
        assertEquals(DepartureRecommendation.InsufficientForecast, recommendDeparture(unknown, null))
        val partial =
            recommendDeparture(rankDepartureSlots(listOf(slot(0, Severity.HIGH, partial = true))), null)
                as DepartureRecommendation.Available
        assertEquals(Severity.HIGH, partial.options.single().highestSeverity)
        assertEquals(0, partial.options.single().knownCheckpoints)
    }

    private fun slot(
        index: Int,
        severity: Severity,
        seconds: Long = 120,
        meters: Double = 200.0,
        expired: Boolean = false,
        partial: Boolean = false,
    ): DomainResult<JourneyEvaluation, DepartureSlotError> {
        val departure = anchor.plusSeconds(1_800L * index)
        val arrival = departure.plusSeconds(seconds)
        val missing = if (partial || severity == Severity.UNKNOWN) setOf(HazardField.GUST) else emptySet()
        val reasons =
            if (severity in setOf(Severity.HIGH, Severity.CAUTION)) listOf(HazardReason(HazardKind.RAIN, severity)) else emptyList()
        val assessment = HazardAssessment(RiskProfile.V1, WeatherSource.OpenMeteo, departure, severity, reasons, missing)
        val checkpoints =
            listOf(
                TimedCheckpoint(RoutePosition(RoutePoint.of(0.0, 0.0), 0.0, 0.0), departure, departure, ZoneOffset.UTC, false, null),
                TimedCheckpoint(
                    RoutePosition(RoutePoint.of(0.0, 1.0), meters, seconds.toDouble()),
                    arrival,
                    arrival,
                    ZoneOffset.UTC,
                    false,
                    0,
                ),
            ).map { AssessedCheckpoint(it, assessment) }
        val expiresAt = if (expired) anchor else anchor.plusSeconds(1)
        return DomainResult.Success(
            JourneyEvaluation(
                departure,
                anchor,
                checkpoints.map {
                    JourneyCheckpointEvaluation(it, null, anchor, expiresAt, null)
                },
                mergeHazardZones(checkpoints),
            ),
        )
    }

    private val anchor = Instant.parse("2026-10-25T00:30:00Z")
}
