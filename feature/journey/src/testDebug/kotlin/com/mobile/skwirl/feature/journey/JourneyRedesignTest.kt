package com.mobile.skwirl.feature.journey

import com.mobile.skwirl.core.designsystem.component.MascotPose
import com.mobile.skwirl.core.domain.hazard.HazardKind
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.HazardZone
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.route.Route
import com.mobile.skwirl.core.domain.route.RouteLeg
import com.mobile.skwirl.feature.journey.checkpoints.checkpointId
import com.mobile.skwirl.feature.journey.checkpoints.timelineSamplePlan
import com.mobile.skwirl.feature.journey.route.RouteMapBounds
import com.mobile.skwirl.feature.journey.route.calmShare
import com.mobile.skwirl.feature.journey.route.checkpointJson
import com.mobile.skwirl.feature.journey.route.routeMapLine
import com.mobile.skwirl.feature.journey.route.routeMapModel
import com.mobile.skwirl.feature.journey.route.worstSeverity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** The pure parts of the V-006..V-008 redesign: hero mood, summary figures and the map's GeoJSON. */
class JourneyRedesignTest {
    @Test
    fun moodFollowsTheWorstReasonOnTheRoute() =
        runBlocking {
            val evaluation = timelineSamplePlan().initialEvaluation
            val mood = evaluation.mood()
            val origin =
                evaluation.checkpoints
                    .first()
                    .assessed.checkpoint
            assertEquals(JourneyRemark.Hazard(HazardKind.WIND_GUST, Severity.HIGH, origin.localArrival), mood.remark)
            assertEquals(MascotPose.WINDY, mood.pose)
        }

    @Test
    fun summaryFiguresComeFromZones() =
        runBlocking {
            val plan = timelineSamplePlan()
            val evaluation = plan.initialEvaluation
            assertEquals(Severity.HIGH, evaluation.worstSeverity())
            // Zones: HIGH 0–25 %, LOW 25–75 %, UNKNOWN 75–100 %.
            assertEquals(50, evaluation.calmShare(plan.providedRoute.route.totalMeters))
            assertEquals(null, evaluation.calmShare(0.0))
        }

    @Test
    fun mapModelCutsTheLineByZoneAndMarksTheSelectedCheckpoint() =
        runBlocking {
            val plan = timelineSamplePlan()
            val evaluation = plan.initialEvaluation
            val selected = evaluation.checkpoints[1].checkpointId
            val labels = evaluation.checkpoints.indices.map { if (it == 0) "Krk \"Bay\" 11°" else "" }
            val model = routeMapModel(plan.providedRoute.route, evaluation, selected, labels)

            val severities = Regex(""""severity":"(\w+)"""").findAll(model.lineJson).map { it.groupValues[1] }.toList()
            assertEquals(listOf("HIGH", "LOW", "UNKNOWN"), severities)
            assertEquals(evaluation.checkpoints.size, Regex(""""type":"Point"""").findAll(model.checkpointJson).count())
            assertEquals(1, Regex(""""selected":true""").findAll(model.checkpointJson).count())
            assertTrue(model.checkpointJson.contains(""""id":"$selected""""))
            // Origin, the sample's stop and destination are places; the label is escaped JSON.
            val places =
                evaluation.checkpoints.withIndex().count { (index, step) ->
                    index == 0 || index == evaluation.checkpoints.lastIndex || step.assessed.checkpoint.completedLegIndex != null
                }
            assertEquals(3, places)
            assertEquals(places, Regex(""""place":true""").findAll(model.checkpointJson).count())
            assertTrue(model.checkpointJson.contains(""""label":"Krk \"Bay\" 11°""""))
            assertEquals(RouteMapBounds(south = 0.0, west = 0.0, north = 0.0, east = 2.0), model.bounds)
        }

    @Test
    fun aRouteAcrossTheAntimeridianTakesTheShortWayOnTheMap() {
        val route =
            (
                Route.create(
                    listOf(
                        RouteLeg(
                            points = listOf(Coordinates.of(-17.0, 179.0), Coordinates.of(-17.0, -179.0)),
                            legMeters = 200_000.0,
                            legSeconds = 7_200.0,
                        ),
                    ),
                ) as DomainResult.Success
            ).value
        val now = Instant.parse("2026-12-11T08:00:00Z")

        fun zone(
            start: Double,
            end: Double,
            severity: Severity,
        ) = HazardZone(start, end, now, now, severity, emptyList(), emptySet(), emptyList())

        val line = routeMapLine(route, listOf(zone(0.0, 100_000.0, Severity.LOW), zone(100_000.0, 200_000.0, Severity.HIGH)))

        // The zones meet at 180°, the route's own midpoint, not at 0° on the far side of the world.
        assertTrue(line.json.contains("[179.000000,-17.000000],[180.000000,-17.000000]"))
        assertTrue(line.json.contains("[180.000000,-17.000000],[181.000000,-17.000000]"))
        // The camera spans the 2° the route covers.
        assertEquals(RouteMapBounds(south = -17.0, west = 179.0, north = -17.0, east = 181.0), line.bounds)
    }

    @Test
    fun daylightFollowsTheSun() {
        val zagreb = 45.81 to 15.98
        assertTrue(isDaylight(zagreb.first, zagreb.second, Instant.parse("2026-06-21T10:00:00Z")))
        assertFalse(isDaylight(zagreb.first, zagreb.second, Instant.parse("2026-12-21T17:00:00Z")))
        // Mid-December sunrise in Zagreb is about 07:30 local (06:30 UTC).
        assertFalse(isDaylight(zagreb.first, zagreb.second, Instant.parse("2026-12-15T06:00:00Z")))
        assertTrue(isDaylight(zagreb.first, zagreb.second, Instant.parse("2026-12-15T07:15:00Z")))
    }
}
