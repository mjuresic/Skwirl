package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.domain.journey.ProvidedRoute
import com.mobile.skwirl.core.domain.journey.Route
import com.mobile.skwirl.core.domain.journey.RouteLeg
import com.mobile.skwirl.core.domain.journey.RoutePoint
import com.mobile.skwirl.core.domain.journey.RouteProviderError
import com.mobile.skwirl.core.domain.journey.RouteSource
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.result.map
import com.mobile.skwirl.core.domain.result.mapError
import kotlinx.serialization.json.Json
import java.util.Collections
import kotlin.math.abs

private const val COORDINATE_DIMENSIONS = 2
private const val WAYPOINT_TOLERANCE_DEGREES = 0.000001

internal object DirectionsParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(
        body: String,
        expectedWaypoints: Int,
        source: RouteSource,
    ): DomainResult<ProvidedRoute, RouteProviderError> =
        try {
            val response = json.decodeFromString<DirectionsResponse>(body)
            when (response.code) {
                "Ok" -> mapRoute(response, expectedWaypoints, source)

                "NoRoute", "NoSegment" -> DomainResult.Failure(RouteProviderError.NoRoute)

                // Mapbox uses InvalidInput; OSRM uses InvalidQuery, InvalidValue and InvalidOptions.
                "InvalidInput", "InvalidQuery", "InvalidValue", "InvalidOptions" -> DomainResult.Failure(RouteProviderError.InvalidRequest)

                else -> invalidResponse()
            }
        } catch (_: IllegalArgumentException) {
            // Serializer and coordinate validation exceptions may include the response values.
            invalidResponse()
        }

    @Suppress("ReturnCount") // Reject inconsistent geometry before indexing it.
    private fun mapRoute(
        response: DirectionsResponse,
        expectedWaypoints: Int,
        source: RouteSource,
    ): DomainResult<ProvidedRoute, RouteProviderError> {
        val route = response.routes.firstOrNull() ?: return invalidResponse()
        if (route.geometry.type != "LineString" || response.waypoints.size != expectedWaypoints ||
            route.legs.size != expectedWaypoints - 1
        ) {
            return invalidResponse()
        }

        val waypoints = response.waypoints.map { point(it.location) }
        val points = route.geometry.coordinates.map(::point)
        val legs = splitLegs(route.legs, points, waypoints) ?: return invalidResponse()
        return Route
            .create(legs)
            .mapError { RouteProviderError.InvalidResponse }
            .map {
                val incidents = if (source == RouteSource.MAPBOX_DIRECTIONS) roadIncidents(it, route.legs) else null
                ProvidedRoute(it, Collections.unmodifiableList(waypoints), source, roadSpans(it, route.legs), incidents)
            }
    }

    private fun point(pair: List<Double>): RoutePoint {
        require(pair.size == COORDINATE_DIMENSIONS)
        val (longitude, latitude) = pair
        return requireNotNull(RoutePoint.create(latitude, longitude).getOrNull())
    }

    private fun invalidResponse() = DomainResult.Failure(RouteProviderError.InvalidResponse)
}

/** The overview contains the whole route. Each annotation list covers only its own leg. */
@Suppress("ReturnCount") // A malformed leg prevents slicing the remaining geometry.
private fun splitLegs(
    legs: List<DirectionsLeg>,
    points: List<RoutePoint>,
    waypoints: List<RoutePoint>,
): List<RouteLeg>? {
    if (points.size < waypoints.size || !points.first().matches(waypoints.first())) return null

    var start = 0
    return legs.mapIndexed { index, leg ->
        val distances = leg.annotation?.distance
        val durations = leg.annotation?.duration
        val waypoint = waypoints[index + 1]
        val end =
            when {
                index == legs.lastIndex -> points.lastIndex

                distances != null -> start + distances.size

                durations != null -> start + durations.size

                // With no annotations to count, use the unique matching snapped vertex.
                else -> ((start + 1) until points.lastIndex).singleOrNull { points[it].matches(waypoint) } ?: return null
            }
        if (end <= start || end !in points.indices || !points[end].matches(waypoint)) return null

        val merged = mergeEmptySegments(points.subList(start, end + 1), distances, durations) ?: return null
        RouteLeg(merged.points, merged.meters, merged.seconds, leg.distance, leg.duration).also { start = end }
    }
}

private class LegGeometry(
    val points: List<RoutePoint>,
    val meters: List<Double>?,
    val seconds: List<Double>?,
)

/**
 * OSRM's full overview repeats a vertex now and then, with a 0 m / 0 s annotation for the empty segment between the
 * copies, and the route model rightly rejects both. Such a segment adds nothing to the route, so its vertex is dropped
 * and its values carried into the next segment (into the previous one at the leg end, which must stay on the
 * waypoint). Only exact zeros are merged: a negative or non-finite value is still an invalid response.
 */
@Suppress("ReturnCount", "CyclomaticComplexMethod") // One pass over the leg with an early exit for malformed input.
private fun mergeEmptySegments(
    points: List<RoutePoint>,
    meters: List<Double>?,
    seconds: List<Double>?,
): LegGeometry? {
    val segments = points.size - 1
    if (meters.sizeDiffers(segments) || seconds.sizeDiffers(segments)) {
        return LegGeometry(points, meters, seconds)
    }
    val outPoints = mutableListOf(points.first())
    val outMeters = meters?.let { mutableListOf<Double>() }
    val outSeconds = seconds?.let { mutableListOf<Double>() }
    var pendingMeters = 0.0
    var pendingSeconds = 0.0
    for (index in 0 until segments) {
        pendingMeters += meters?.get(index) ?: 0.0
        pendingSeconds += seconds?.get(index) ?: 0.0
        val next = points[index + 1]
        val repeated = next.latitude == outPoints.last().latitude && next.longitude == outPoints.last().longitude
        val empty = repeated || (meters != null && pendingMeters == 0.0) || (seconds != null && pendingSeconds == 0.0)
        if (!empty) {
            outPoints += next
            outMeters?.add(pendingMeters)
            outSeconds?.add(pendingSeconds)
            pendingMeters = 0.0
            pendingSeconds = 0.0
        } else if (index == segments - 1) {
            // The leg must end on its waypoint: fold the tail into the last kept segment.
            if (outPoints.size < 2) return null
            outPoints[outPoints.lastIndex] = next
            outMeters?.let { it[it.lastIndex] += pendingMeters }
            outSeconds?.let { it[it.lastIndex] += pendingSeconds }
        }
    }
    return LegGeometry(outPoints, outMeters, outSeconds)
}

private fun List<Double>?.sizeDiffers(expected: Int): Boolean = this != null && size != expected

private fun RoutePoint.matches(other: RoutePoint): Boolean =
    abs(latitude - other.latitude) <= WAYPOINT_TOLERANCE_DEGREES &&
        abs(longitude - other.longitude) <= WAYPOINT_TOLERANCE_DEGREES
