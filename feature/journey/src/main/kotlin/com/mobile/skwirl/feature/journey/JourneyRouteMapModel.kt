package com.mobile.skwirl.feature.journey

import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.JourneyEvaluation
import com.mobile.skwirl.core.domain.journey.Route
import com.mobile.skwirl.core.domain.journey.RoutePosition
import java.util.Locale

/** Bounds of the route geometry, in degrees. */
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
    val lineJson: String,
    val checkpointJson: String,
    val bounds: RouteMapBounds,
)

internal fun routeMapModel(
    route: Route,
    evaluation: JourneyEvaluation,
    selectedCheckpointId: Long?,
    labels: List<String> = emptyList(),
): RouteMapModel =
    RouteMapModel(
        lineJson = routeLineJson(route, evaluation),
        checkpointJson = checkpointJson(evaluation, selectedCheckpointId, labels),
        bounds = route.bounds(),
    )

internal fun routeLineJson(
    route: Route,
    evaluation: JourneyEvaluation,
): String {
    val ranges =
        evaluation.zones
            .map { Triple(it.startDistanceMeters, it.endDistanceMeters, it.severity) }
            .ifEmpty { listOf(Triple(0.0, route.totalMeters, Severity.UNKNOWN)) }
    val features =
        ranges.mapNotNull { (start, end, severity) ->
            val coordinates = route.vertices.slice(start, end)
            if (coordinates.size < 2) {
                null
            } else {
                """{"type":"Feature","properties":{"severity":"${severity.name}"},""" +
                    """"geometry":{"type":"LineString","coordinates":[${coordinates.joinToString(",") { it.json() }}]}}"""
            }
        }
    return featureCollection(features)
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

/** Vertices inside [start, end], with interpolated endpoints, so adjacent zones meet exactly. */
private fun List<RoutePosition>.slice(
    start: Double,
    end: Double,
): List<Pair<Double, Double>> {
    val route = this
    val points =
        buildList<Pair<Double, Double>> {
            add(route.at(start))
            route.filter { it.distanceMeters > start && it.distanceMeters < end }.forEach {
                add(it.point.longitude to it.point.latitude)
            }
            add(route.at(end))
        }
    return points.filterIndexed { index, point -> index == 0 || point != points[index - 1] }
}

private fun List<RoutePosition>.at(distance: Double): Pair<Double, Double> {
    val after = indexOfFirst { it.distanceMeters >= distance }
    if (after <= 0) return (if (after == 0) first() else last()).let { it.point.longitude to it.point.latitude }
    val a = this[after - 1]
    val b = this[after]
    val span = b.distanceMeters - a.distanceMeters
    val t = if (span <= 0.0) 0.0 else (distance - a.distanceMeters) / span
    return (a.point.longitude + (b.point.longitude - a.point.longitude) * t) to
        (a.point.latitude + (b.point.latitude - a.point.latitude) * t)
}

private fun Route.bounds(): RouteMapBounds =
    RouteMapBounds(
        south = vertices.minOf { it.point.latitude },
        west = vertices.minOf { it.point.longitude },
        north = vertices.maxOf { it.point.latitude },
        east = vertices.maxOf { it.point.longitude },
    )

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
