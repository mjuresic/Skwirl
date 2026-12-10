package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.domain.journey.RoadIncident
import com.mobile.skwirl.core.domain.journey.RoadIncidentKind
import com.mobile.skwirl.core.domain.journey.Route

/**
 * Mapbox's live incidents placed on [route] (V-012). An incident's geometry indices count its leg's vertices. The
 * parser may drop repeated vertices, so they are placed by the leg's own annotation distances, scaled onto the leg's
 * route length as road spans are. A leg without usable distances still reports its incidents, over the whole leg:
 * a closure is never dropped for want of a position.
 */
internal fun roadIncidents(
    route: Route,
    legs: List<DirectionsLeg>,
): List<RoadIncident> {
    val incidents = mutableListOf<RoadIncident>()
    var legStart = 0.0
    legs.forEachIndexed { index, leg ->
        val legEnd = route.vertices[route.legEndIndices[index]].distanceMeters
        val offsets = vertexOffsets(leg.annotation?.distance, legEnd - legStart)
        leg.incidents.mapTo(incidents) { incident ->
            val start = offsets?.at(incident.geometryIndexStart) ?: 0.0
            val end = offsets?.at(incident.geometryIndexEnd) ?: (legEnd - legStart)
            RoadIncident(
                kind = incident.kind(),
                startMeters = legStart + minOf(start, end),
                endMeters = legStart + maxOf(start, end),
                description = incident.description?.trim()?.takeIf { it.isNotEmpty() },
            )
        }
        legStart = legEnd
    }
    return incidents.sortedBy { it.startMeters }
}

/** Each leg vertex's distance from the leg start, scaled to [legMeters]; null when the distances are unusable. */
private fun vertexOffsets(
    distances: List<Double>?,
    legMeters: Double,
): List<Double>? {
    val total = distances?.sum() ?: 0.0
    val usable = distances != null && total.isFinite() && total > 0.0 && distances.none { it < 0.0 }
    return if (usable) distances.runningFold(0.0) { at, meters -> at + meters * legMeters / total } else null
}

private fun List<Double>.at(index: Int?): Double? = index?.let { this[it.coerceIn(0, lastIndex)] }

private fun DirectionsIncident.kind(): RoadIncidentKind =
    when {
        closed || type == "road_closure" -> RoadIncidentKind.CLOSED
        type == "construction" -> RoadIncidentKind.WORKS
        type == "lane_restriction" -> RoadIncidentKind.RESTRICTED
        else -> RoadIncidentKind.INCIDENT
    }
