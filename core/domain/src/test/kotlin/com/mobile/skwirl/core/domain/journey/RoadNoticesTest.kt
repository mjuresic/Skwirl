package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.hazard.HazardAssessment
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

class RoadNoticesTest {
    private fun checkpoint(
        meters: Double,
        vararg reasons: HazardReason,
    ): AssessedCheckpoint {
        val position = RoutePosition(requireNotNull(RoutePoint.create(0.0, 0.0).getOrNull()), meters, meters / 30)
        val timed = TimedCheckpoint(position, Instant.EPOCH, Instant.EPOCH, ZoneOffset.UTC, false, null)
        val severity = reasons.map { it.severity }.firstOrNull() ?: Severity.LOW
        return AssessedCheckpoint(
            timed,
            HazardAssessment(RiskProfile.V1, WeatherSource.OpenMeteo, Instant.EPOCH, severity, reasons.toList(), emptySet()),
        )
    }

    private val gustsHigh = HazardReason(HazardKind.WIND_GUST, Severity.HIGH)
    private val freezingCaution = HazardReason(HazardKind.POTENTIAL_FREEZING, Severity.CAUTION)
    private val rainHigh = HazardReason(HazardKind.RAIN, Severity.HIGH)
    private val krkBridge = RoadStructure(RoadStructureKind.BRIDGE, 25_800.0, 27_200.0, "Krčki most")
    private val tunnel = RoadStructure(RoadStructureKind.TUNNEL, 45_500.0, 47_600.0, "Tuhobić")

    @Test
    fun aBridgeTakesTheCheckpointNearestItsMiddle_andATunnelIsSheltered() {
        val checkpoints =
            listOf(
                checkpoint(0.0),
                checkpoint(20_000.0),
                checkpoint(30_000.0, gustsHigh),
                checkpoint(46_000.0, gustsHigh, freezingCaution),
            )
        assertEquals(
            listOf(RoadNotice.Exposed(krkBridge, gustsHigh)),
            roadNotices(listOf(krkBridge, tunnel), incidents = null, checkpoints),
        )
    }

    @Test
    fun checkpointsInsideALongBridgeAllCount_strongestFirst_windOnATie() {
        val viaduct = RoadStructure(RoadStructureKind.BRIDGE, 10_000.0, 14_000.0, null)
        val checkpoints =
            listOf(
                checkpoint(0.0, gustsHigh),
                checkpoint(11_000.0, freezingCaution),
                checkpoint(13_000.0, HazardReason(HazardKind.POTENTIAL_FREEZING, Severity.HIGH), gustsHigh),
            )
        assertEquals(listOf(RoadNotice.Exposed(viaduct, gustsHigh)), roadNotices(listOf(viaduct), null, checkpoints))
    }

    @Test
    fun rainOrALowRiskDoesNotExposeABridge_andNoCheckpointsMeansNoExposure() {
        val calm = listOf(checkpoint(26_000.0, rainHigh, HazardReason(HazardKind.WIND_GUST, Severity.LOW)))
        assertTrue(roadNotices(listOf(krkBridge), null, calm).isEmpty())
        assertTrue(roadNotices(listOf(krkBridge), null, emptyList()).isEmpty())
    }

    @Test
    fun liveIncidentsAndExposedBridgesComeInRouteOrder() {
        val closed = RoadIncident(RoadIncidentKind.CLOSED, 40_000.0, 41_000.0, "Closed for maintenance")
        val works = RoadIncident(RoadIncidentKind.WORKS, 5_000.0, 6_000.0, null)
        val notices = roadNotices(listOf(krkBridge), listOf(closed, works), listOf(checkpoint(26_000.0, gustsHigh)))
        assertEquals(
            listOf(RoadNotice.Live(works), RoadNotice.Exposed(krkBridge, gustsHigh), RoadNotice.Live(closed)),
            notices,
        )
    }
}
