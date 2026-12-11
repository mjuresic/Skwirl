package com.mobile.skwirl.feature.journey.route

import androidx.compose.runtime.Immutable
import com.mobile.skwirl.core.domain.journey.JourneyCheckpointEvaluation
import com.mobile.skwirl.core.domain.route.ProvidedRoute
import com.mobile.skwirl.core.domain.route.RoutePoint

/**
 * What the driver sees between places (V-011): the road the provider named and the nearest town, by checkpoint
 * position. Either can be missing: offline, the checkpoint keeps its number and distance.
 */
@Immutable
internal class RoadsideNames(
    private val route: ProvidedRoute?,
    private val towns: Map<RoutePoint, String>,
) {
    fun road(step: JourneyCheckpointEvaluation): String? = route?.roadAt(step.assessed.checkpoint.position.distanceMeters)?.label

    fun town(step: JourneyCheckpointEvaluation): String? = towns[step.assessed.checkpoint.position.point]

    /** The road's label at [meters] along the route, for road notices (V-012). */
    fun roadAt(meters: Double): String? = route?.roadAt(meters)?.label

    companion object {
        val None = RoadsideNames(null, emptyMap())
    }
}

/** Origin, destination and every stop are places; the checkpoints between them are not. */
internal fun isPlace(
    step: JourneyCheckpointEvaluation,
    index: Int,
    lastIndex: Int,
) = index == 0 || index == lastIndex || step.assessed.checkpoint.completedLegIndex != null
