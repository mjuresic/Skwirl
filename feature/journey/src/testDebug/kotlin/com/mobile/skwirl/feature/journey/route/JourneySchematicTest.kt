package com.mobile.skwirl.feature.journey.route

import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.mergeHazardZones
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.feature.journey.checkpoints.checkpointId
import com.mobile.skwirl.feature.journey.checkpoints.timelineSamplePlan
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

class JourneySchematicTest {
    @Test
    fun usesTimelineZoneBoundariesAndCheckpointIds() =
        runBlocking {
            val plan = timelineSamplePlan()
            val evaluation = plan.initialEvaluation
            val schematic = evaluation.toRouteSchematic(plan.providedRoute.route.totalMeters)
            assertEquals(listOf(Severity.HIGH, Severity.LOW, Severity.UNKNOWN), schematic.segments.map { it.severity })
            assertEquals(listOf(0f, 0.25f, 0.75f), schematic.segments.map { it.start })
            assertEquals(listOf(0.25f, 0.75f, 1f), schematic.segments.map { it.end })
            assertEquals(listOf(0f, 0.5f, 1f), schematic.checkpoints.map { it.fraction })
            assertEquals(evaluation.checkpoints.map { it.checkpointId }, schematic.checkpoints.map { it.id })
            assertEquals(0.5f, requireNotNull(schematic.selectedCheckpoint(evaluation.checkpoints[1].checkpointId)).fraction)
            assertNull(schematic.selectedCheckpoint(null))
            assertNull(schematic.selectedCheckpoint(Long.MIN_VALUE))
        }

    @Test
    fun schematicPositionsStayFixedAfterAssessmentChanges() =
        runBlocking {
            val plan = timelineSamplePlan()
            val initial = plan.initialEvaluation
            val shifted =
                plan.evaluate(initial.departure.plus(Duration.ofHours(2)), initial.evaluatedAt)
                    as DomainResult.Success
            val meters = plan.providedRoute.route.totalMeters
            val before = initial.toRouteSchematic(meters)
            val unknown =
                initial.zones
                    .last()
                    .evidence
                    .single()
                    .assessment
            val reassessed = shifted.value.checkpoints.map { it.copy(assessed = it.assessed.copy(assessment = unknown)) }
            val after =
                shifted.value
                    .copy(checkpoints = reassessed, zones = mergeHazardZones(reassessed.map { it.assessed }))
                    .toRouteSchematic(meters)
            assertEquals(before.checkpoints, after.checkpoints)
            assertTrue(before.segments != after.segments)
            assertEquals(listOf(SchematicSegment(0f, 1f, Severity.UNKNOWN)), after.segments)
        }
}
