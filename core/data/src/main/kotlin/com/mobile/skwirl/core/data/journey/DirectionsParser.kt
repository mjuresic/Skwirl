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
            .map { ProvidedRoute(it, Collections.unmodifiableList(waypoints), source) }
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

        RouteLeg(points.subList(start, end + 1), distances, durations, leg.distance, leg.duration).also { start = end }
    }
}

private fun RoutePoint.matches(other: RoutePoint): Boolean =
    abs(latitude - other.latitude) <= WAYPOINT_TOLERANCE_DEGREES &&
        abs(longitude - other.longitude) <= WAYPOINT_TOLERANCE_DEGREES
