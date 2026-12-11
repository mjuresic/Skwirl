package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.route.RoutePoint
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Collections

data class JourneyStop(
    val point: RoutePoint,
    val dwell: Duration,
)

/** Reconstructable inputs for saved state. Their owner can persist these values and replan on restore. */
class JourneyInputs(
    val origin: RoutePoint,
    val destination: RoutePoint,
    stops: List<JourneyStop>,
    val departure: Instant,
    val displayZone: ZoneId,
) {
    val stops: List<JourneyStop> = Collections.unmodifiableList(stops.toList())

    internal fun points(): List<RoutePoint> =
        buildList {
            add(origin)
            this@JourneyInputs.stops.forEach { add(it.point) }
            add(destination)
        }
}
