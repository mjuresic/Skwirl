package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.result.DomainResult
import java.util.Collections

typealias RoutePoint = Coordinates

/**
 * One provider leg in travel order. Points include both endpoints. A present annotation list must
 * have exactly one positive finite value per segment. A missing list requires its provider leg total.
 */
data class RouteLeg(
    val points: List<RoutePoint>,
    val segmentMeters: List<Double>? = null,
    val segmentSeconds: List<Double>? = null,
    val legMeters: Double? = null,
    val legSeconds: Double? = null,
)

data class RoutePosition(
    val point: RoutePoint,
    val distanceMeters: Double,
    val driveSeconds: Double,
)

enum class RouteMetric { METERS, SECONDS }

sealed interface RouteError {
    data object EmptyRoute : RouteError

    data class ShortLeg(
        val leg: Int,
    ) : RouteError

    data class DisconnectedLeg(
        val leg: Int,
    ) : RouteError

    data class RepeatedPoint(
        val leg: Int,
        val segment: Int,
    ) : RouteError

    data class CountMismatch(
        val leg: Int,
        val metric: RouteMetric,
        val expected: Int,
        val actual: Int,
    ) : RouteError

    /** Null segment identifies a missing or unusable fallback leg total. */
    data class InvalidMetric(
        val leg: Int,
        val metric: RouteMetric,
        val segment: Int?,
    ) : RouteError
}

/**
 * Immutable cumulative index. Construction takes O(n) time and space. Lookups take O(log n).
 * Queries require a finite value in the closed interval from zero to the corresponding route total.
 * Times include driving only. Each leg ends at the vertex given by [legEndIndices].
 */
class Route private constructor(
    val vertices: List<RoutePosition>,
    val legEndIndices: List<Int>,
    val degradedEta: Boolean,
) {
    val totalMeters: Double get() = vertices.last().distanceMeters
    val totalDriveSeconds: Double get() = vertices.last().driveSeconds

    fun atDistanceMeters(meters: Double): RoutePosition = lookup(meters, RoutePosition::distanceMeters)

    fun atDriveSeconds(seconds: Double): RoutePosition = lookup(seconds, RoutePosition::driveSeconds)

    private fun lookup(
        target: Double,
        axis: (RoutePosition) -> Double,
    ): RoutePosition {
        require(target in 0.0..axis(vertices.last()))
        // Double.compare distinguishes negative zero, while both zeros denote the origin.
        val index = if (target == 0.0) 0 else vertices.binarySearchBy(target, selector = axis)
        if (index >= 0) return vertices[index]
        val next = vertices[-index - 1]
        val previous = vertices[-index - 2]
        val fraction = (target - axis(previous)) / (axis(next) - axis(previous))
        return RoutePosition(
            interpolatePoint(previous.point, next.point, fraction),
            interpolate(previous.distanceMeters, next.distanceMeters, fraction),
            interpolate(previous.driveSeconds, next.driveSeconds, fraction),
        )
    }

    companion object {
        fun create(legs: List<RouteLeg>): DomainResult<Route, RouteError> {
            val vertices = ArrayList<RoutePosition>()
            val legEnds = ArrayList<Int>()
            var degraded = false
            for ((index, leg) in legs.withIndex()) {
                val error = appendLeg(index, leg, vertices)
                if (error != null) return DomainResult.Failure(error)
                legEnds.add(vertices.lastIndex)
                degraded = degraded || leg.segmentMeters == null || leg.segmentSeconds == null
            }
            return if (vertices.isEmpty()) {
                DomainResult.Failure(RouteError.EmptyRoute)
            } else {
                DomainResult.Success(Route(Collections.unmodifiableList(vertices), Collections.unmodifiableList(legEnds), degraded))
            }
        }
    }
}
