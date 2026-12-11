package com.mobile.skwirl.feature.journey.route

import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.HazardZone
import com.mobile.skwirl.core.domain.journey.JourneyEvaluation
import com.mobile.skwirl.core.domain.route.Route
import com.mobile.skwirl.feature.journey.checkpoints.checkpointId
import java.util.Locale

/**
 * Bounds of the route geometry, in degrees. Longitudes are unwrapped along the route, so a route across the
 * antimeridian has `east` past 180° instead of a box around the whole world.
 */
internal data class RouteMapBounds(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double,
)

/**
 * GeoJSON for the map: the route line cut at hazard-zone boundaries (one feature per zone, `severity` property), and
 * one point per checkpoint (`id`, `severity`, `selected`, `place`, `label`). Origin, stops and destination are
 * `place`s, drawn larger and labelled first. Colours are applied by the map layer, so this stays pure.
 */
internal data class RouteMapModel(
    val line: RouteMapLine,
    val checkpointJson: String,
) {
    val lineJson: String get() = line.json
    val bounds: RouteMapBounds get() = line.bounds
}

/** The route line and its camera bounds: they change with the route and its zones, not with a selection or labels. */
internal data class RouteMapLine(
    val json: String,
    val bounds: RouteMapBounds,
)

internal fun routeMapModel(
    route: Route,
    evaluation: JourneyEvaluation,
    selectedCheckpointId: Long?,
    labels: List<String> = emptyList(),
): RouteMapModel =
    RouteMapModel(
        line = routeMapLine(route, evaluation.zones),
        checkpointJson = checkpointJson(evaluation, selectedCheckpointId, labels),
    )

internal fun routeMapLine(
    route: Route,
    zones: List<HazardZone>,
): RouteMapLine {
    val longitudes = route.unwrappedLongitudes()
    val ranges =
        zones
            .map { Triple(it.startDistanceMeters, it.endDistanceMeters, it.severity) }
            .ifEmpty { listOf(Triple(0.0, route.totalMeters, Severity.UNKNOWN)) }
    val features =
        ranges.mapNotNull { (start, end, severity) ->
            val coordinates = route.slice(longitudes, start, end)
            if (coordinates.size < 2) {
                null
            } else {
                """{"type":"Feature","properties":{"severity":"${severity.name}"},""" +
                    """"geometry":{"type":"LineString","coordinates":[${coordinates.joinToString(",") { it.json() }}]}}"""
            }
        }
    val bounds =
        RouteMapBounds(
            south = route.vertices.minOf { it.point.latitude },
            west = longitudes.min(),
            north = route.vertices.maxOf { it.point.latitude },
            east = longitudes.max(),
        )
    return RouteMapLine(featureCollection(features), bounds)
}

internal fun checkpointJson(
    evaluation: JourneyEvaluation,
    selectedCheckpointId: Long?,
    labels: List<String> = emptyList(),
): String =
    featureCollection(
        evaluation.checkpoints.mapIndexed { index, step ->
            val point = step.assessed.checkpoint.position.point
            val id = step.checkpointId
            val end = index == 0 || index == evaluation.checkpoints.lastIndex
            val place = end || step.assessed.checkpoint.completedLegIndex != null
            val label = labels.getOrNull(index).orEmpty().jsonEscaped()
            """{"type":"Feature","properties":{"id":"$id","severity":"${step.assessed.assessment.severity.name}",""" +
                """"selected":${id == selectedCheckpointId},"end":$end,"place":$place,"label":"$label"},""" +
                """"geometry":{"type":"Point","coordinates":${Pair(point.longitude, point.latitude).json()}}}"""
        },
    )

/**
 * Each vertex's longitude, continued across the antimeridian: every step takes the short way round, as the route
 * index does, so 179° → -179° becomes 179° → 181° and MapLibre draws the short line instead of one around the world.
 */
private fun Route.unwrappedLongitudes(): DoubleArray {
    val result = DoubleArray(vertices.size)
    vertices.forEachIndexed { index, vertex ->
        result[index] =
            if (index == 0) {
                vertex.point.longitude
            } else {
                result[index - 1] + shortDelta(vertices[index - 1].point.longitude, vertex.point.longitude)
            }
    }
    return result
}

private fun shortDelta(
    from: Double,
    to: Double,
): Double {
    val delta = (to - from) % FULL_TURN
    return when {
        delta > HALF_TURN -> delta - FULL_TURN
        delta < -HALF_TURN -> delta + FULL_TURN
        else -> delta
    }
}

/** Vertices inside [start, end], with interpolated endpoints, so adjacent zones meet exactly. */
private fun Route.slice(
    longitudes: DoubleArray,
    start: Double,
    end: Double,
): List<Pair<Double, Double>> {
    val points =
        buildList<Pair<Double, Double>> {
            add(at(longitudes, start))
            vertices.forEachIndexed { index, vertex ->
                if (vertex.distanceMeters > start && vertex.distanceMeters < end) add(longitudes[index] to vertex.point.latitude)
            }
            add(at(longitudes, end))
        }
    return points.filterIndexed { index, point -> index == 0 || point != points[index - 1] }
}

/** The route's own interpolation ([Route.atDistanceMeters]), moved onto the unwrapped longitude of its segment. */
private fun Route.at(
    longitudes: DoubleArray,
    distance: Double,
): Pair<Double, Double> {
    val position = atDistanceMeters(distance.coerceIn(0.0, totalMeters))
    val after = vertices.indexOfFirst { it.distanceMeters >= position.distanceMeters }.coerceAtLeast(0)
    val longitude = longitudes[after] + shortDelta(vertices[after].point.longitude, position.point.longitude)
    return longitude to position.point.latitude
}

private fun featureCollection(features: List<String>): String =
    """{"type":"FeatureCollection","features":[${features.joinToString(",")}]}"""

private fun String.jsonEscaped(): String =
    buildString {
        for (char in this@jsonEscaped) {
            when {
                char == '"' || char == '\\' -> append('\\').append(char)
                char < ' ' -> append(String.format(Locale.ROOT, "\\u%04x", char.code))
                else -> append(char)
            }
        }
    }

private fun Pair<Double, Double>.json(): String = String.format(Locale.ROOT, "[%.6f,%.6f]", first, second)

private const val HALF_TURN = 180.0
private const val FULL_TURN = 360.0
