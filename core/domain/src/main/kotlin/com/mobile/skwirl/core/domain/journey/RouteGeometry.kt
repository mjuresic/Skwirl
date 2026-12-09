package com.mobile.skwirl.core.domain.journey

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

private const val HALF_TURN = 180.0
private const val FULL_TURN = 360.0

private fun shortLongitudeDelta(
    start: Double,
    end: Double,
): Double {
    val delta = end - start
    return when {
        delta > HALF_TURN -> (end - HALF_TURN) - (start + HALF_TURN)
        delta < -HALF_TURN -> (end + HALF_TURN) - (start - HALF_TURN)
        else -> delta
    }
}

internal fun sameLocation(
    a: RoutePoint,
    b: RoutePoint,
): Boolean =
    a.latitude == b.latitude && (abs(a.latitude) == RoutePoint.MAX_LATITUDE || shortLongitudeDelta(a.longitude, b.longitude) == 0.0)

/** Haversine central angle. Used only as a relative weight when dividing a known provider road length. */
internal fun segmentAngle(
    a: RoutePoint,
    b: RoutePoint,
): Double {
    val halfLat = Math.toRadians(b.latitude - a.latitude) / 2
    val halfLon = Math.toRadians(shortLongitudeDelta(a.longitude, b.longitude)) / 2
    val cosineProduct = cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude))
    return 2 * asin(hypot(sin(halfLat), sqrt(cosineProduct) * sin(halfLon)).coerceAtMost(1.0))
}

internal fun interpolate(
    start: Double,
    end: Double,
    fraction: Double,
): Double = start + (end - start) * fraction

internal fun interpolatePoint(
    a: RoutePoint,
    b: RoutePoint,
    fraction: Double,
): RoutePoint {
    val lon = a.longitude + shortLongitudeDelta(a.longitude, b.longitude) * fraction
    val wrapped =
        when {
            lon > HALF_TURN -> lon - FULL_TURN
            lon < -HALF_TURN -> lon + FULL_TURN
            else -> lon
        }
    val latitude = interpolate(a.latitude, b.latitude, fraction).coerceIn(RoutePoint.MIN_LATITUDE, RoutePoint.MAX_LATITUDE)
    return RoutePoint.of(latitude, wrapped)
}
