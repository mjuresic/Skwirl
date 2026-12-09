package com.mobile.skwirl.core.domain.journey

/** Missing distances divide provider leg meters by angular length. Missing times divide provider
 * leg seconds by road distance (constant speed within that leg). Present annotations take priority.
 */
@Suppress("ReturnCount") // one early typed error per validation stage
internal fun appendLeg(
    index: Int,
    leg: RouteLeg,
    vertices: MutableList<RoutePosition>,
): RouteError? {
    val points = leg.points.toTypedArray()
    val count = points.size - 1
    val meters = leg.segmentMeters?.toDoubleArray()
    val seconds = leg.segmentSeconds?.toDoubleArray()
    val error =
        validatePoints(index, points, vertices.lastOrNull()?.point)
            ?: validateMetric(index, RouteMetric.METERS, count, meters, leg.legMeters)
            ?: validateMetric(index, RouteMetric.SECONDS, count, seconds, leg.legSeconds)
    if (error != null) return error

    val distances =
        meters?.toPrefixes() ?: scalePrefixes(
            DoubleArray(count) { segmentAngle(points[it], points[it + 1]) }.toPrefixes(),
            leg.legMeters!!,
        )
    var previousDistance = 0.0
    for (i in distances.indices) {
        if (!distances[i].isFinite() || distances[i] <= previousDistance) return RouteError.InvalidMetric(index, RouteMetric.METERS, i)
        previousDistance = distances[i]
    }
    val times = seconds?.toPrefixes() ?: scalePrefixes(distances, leg.legSeconds!!)
    if (vertices.isEmpty()) vertices.add(RoutePosition(points.first(), 0.0, 0.0))
    return appendSegments(index, points, vertices, distances, times)
}

private fun validatePoints(
    index: Int,
    points: Array<RoutePoint>,
    previousEnd: RoutePoint?,
): RouteError? =
    when {
        points.size < 2 -> {
            RouteError.ShortLeg(index)
        }

        previousEnd != null && !sameLocation(previousEnd, points.first()) -> {
            RouteError.DisconnectedLeg(index)
        }

        else -> {
            (0 until points.lastIndex)
                .firstOrNull { sameLocation(points[it], points[it + 1]) }
                ?.let { RouteError.RepeatedPoint(index, it) }
        }
    }

private fun validateMetric(
    index: Int,
    metric: RouteMetric,
    count: Int,
    values: DoubleArray?,
    fallback: Double?,
): RouteError? =
    when {
        values == null && (fallback == null || !fallback.isFinite() || fallback <= 0.0) -> {
            RouteError.InvalidMetric(index, metric, null)
        }

        values == null -> {
            null
        }

        values.size != count -> {
            RouteError.CountMismatch(index, metric, count, values.size)
        }

        else -> {
            val invalid = values.indexOfFirst { !it.isFinite() || it <= 0.0 }
            if (invalid >= 0) RouteError.InvalidMetric(index, metric, invalid) else null
        }
    }

private fun DoubleArray.toPrefixes(): DoubleArray {
    for (i in 1 until size) this[i] += this[i - 1]
    return this
}

private fun scalePrefixes(
    weights: DoubleArray,
    total: Double,
): DoubleArray = DoubleArray(weights.size) { total * (weights[it] / weights.last()) }

private fun appendSegments(
    index: Int,
    points: Array<RoutePoint>,
    vertices: MutableList<RoutePosition>,
    meters: DoubleArray,
    seconds: DoubleArray,
): RouteError? {
    val start = vertices.last()
    for (i in meters.indices) {
        val previous = vertices.last()
        val distance = start.distanceMeters + meters[i]
        val time = start.driveSeconds + seconds[i]
        val invalid =
            when {
                !distance.isFinite() || distance <= previous.distanceMeters -> RouteMetric.METERS
                !time.isFinite() || time <= previous.driveSeconds -> RouteMetric.SECONDS
                else -> null
            }
        if (invalid != null) return RouteError.InvalidMetric(index, invalid, i)
        vertices.add(RoutePosition(points[i + 1], distance, time))
    }
    return null
}
