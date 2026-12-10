package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.domain.journey.RoadSpan
import com.mobile.skwirl.core.domain.journey.Route

/**
 * The roads of each leg from the provider's steps (V-011). Step distances are the provider's own rounding of the same
 * leg, so each leg's steps are scaled onto that leg of [route]. Consecutive steps on the same road become one span; a
 * step with no name or number leaves a gap. A leg whose steps are missing or carry an invalid distance names no roads:
 * names are a convenience and never fail the route.
 */
internal fun roadSpans(
    route: Route,
    legs: List<DirectionsLeg>,
): List<RoadSpan> {
    val spans = mutableListOf<RoadSpan>()
    var legStart = 0.0
    legs.forEachIndexed { index, leg ->
        val legEnd = route.vertices[route.legEndIndices[index]].distanceMeters
        val stepTotal = leg.steps.sumOf { it.distance }
        if (stepTotal > 0.0 && stepTotal.isFinite() && leg.steps.all { it.distance >= 0.0 }) {
            val scale = (legEnd - legStart) / stepTotal
            var at = legStart
            for (step in leg.steps) {
                val start = at
                at = (at + step.distance * scale).coerceAtMost(legEnd)
                val ref =
                    step.ref
                        ?.substringBefore(';')
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                val name = step.name?.trim()?.takeIf { it.isNotEmpty() }
                if (at > start && (ref != null || name != null)) spans.appendOrExtend(RoadSpan(start, at, ref, name))
            }
        }
        legStart = legEnd
    }
    return spans
}

private fun MutableList<RoadSpan>.appendOrExtend(span: RoadSpan) {
    val last = lastOrNull()
    if (last != null && last.continuesWith(span)) {
        set(lastIndex, last.copy(endMeters = span.endMeters))
    } else {
        add(span)
    }
}

/** The same road picks up exactly where this span ends: one span, not two. */
private fun RoadSpan.continuesWith(next: RoadSpan) = endMeters == next.startMeters && ref == next.ref && name == next.name
