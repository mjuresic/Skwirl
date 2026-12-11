package com.mobile.skwirl.feature.journey.route

import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.JourneyEvaluation
import com.mobile.skwirl.feature.journey.checkpoints.checkpointId

internal data class SchematicSegment(
    val start: Float,
    val end: Float,
    val severity: Severity,
)

internal data class SchematicCheckpoint(
    val id: Long,
    val fraction: Float,
)

internal data class RouteSchematic(
    val segments: List<SchematicSegment>,
    val checkpoints: List<SchematicCheckpoint>,
) {
    fun selectedCheckpoint(id: Long?): SchematicCheckpoint? = checkpoints.firstOrNull { it.id == id }
}

/** Distance-proportional layout. ETA and severity changes leave the route axis and marker positions intact. */
internal fun JourneyEvaluation.toRouteSchematic(totalMeters: Double): RouteSchematic =
    RouteSchematic(
        segments =
            zones.map { zone ->
                SchematicSegment(
                    (zone.startDistanceMeters / totalMeters).toFloat(),
                    (zone.endDistanceMeters / totalMeters).toFloat(),
                    zone.severity,
                )
            },
        checkpoints =
            checkpoints.map { step ->
                SchematicCheckpoint(
                    step.checkpointId,
                    (step.assessed.checkpoint.position.distanceMeters / totalMeters).toFloat(),
                )
            },
    )
