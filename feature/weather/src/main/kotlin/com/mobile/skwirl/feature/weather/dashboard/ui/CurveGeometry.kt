package com.mobile.skwirl.feature.weather.dashboard.ui

import kotlin.math.sqrt

/** Fritsch–Carlson limit: tangents inside this circle keep every segment monotone. */
private const val MONOTONE_LIMIT = 9f
private const val MONOTONE_SCALE = 3f
private const val THIRD = 1f / 3f

/** One cubic Bézier segment between two neighbouring hours, in index units (x) and the caller's y units. */
internal data class CurveSegment(
    val startIndex: Int,
    val y0: Float,
    val control1: Float,
    val control2: Float,
    val y1: Float,
) {
    val endIndex: Int get() = startIndex + 1
}

/**
 * Consecutive known values: the curve is broken at every missing hour and never interpolated across it
 * (VISUAL_DIRECTION.md §6.1).
 */
internal data class CurveRun(
    val firstIndex: Int,
    val values: List<Float>,
    val segments: List<CurveSegment>,
) {
    val lastIndex: Int get() = firstIndex + values.size - 1
}

/**
 * Monotone cubic tangents (Fritsch–Carlson) for equally spaced [ys], one x unit apart. The resulting Hermite curve never
 * overshoots a value: between two hours it stays inside their range, and a flat pair stays flat.
 */
internal fun monotoneTangents(ys: List<Float>): FloatArray {
    val n = ys.size
    val tangents = FloatArray(n)
    if (n < 2) return tangents
    val slopes = FloatArray(n - 1) { ys[it + 1] - ys[it] }
    tangents[0] = slopes[0]
    tangents[n - 1] = slopes[n - 2]
    for (k in 1 until n - 1) {
        tangents[k] = if (slopes[k - 1] * slopes[k] <= 0f) 0f else (slopes[k - 1] + slopes[k]) / 2f
    }
    for (k in 0 until n - 1) {
        if (slopes[k] == 0f) {
            tangents[k] = 0f
            tangents[k + 1] = 0f
            continue
        }
        val a = tangents[k] / slopes[k]
        val b = tangents[k + 1] / slopes[k]
        val s = a * a + b * b
        if (s > MONOTONE_LIMIT) {
            val t = MONOTONE_SCALE / sqrt(s)
            tangents[k] = t * a * slopes[k]
            tangents[k + 1] = t * b * slopes[k]
        }
    }
    return tangents
}

/** Splits [values] at `null`s into runs and builds each run's monotone cubic segments. */
internal fun curveRuns(values: List<Float?>): List<CurveRun> {
    val runs = mutableListOf<CurveRun>()
    var start = -1
    for (index in 0..values.size) {
        val known = index < values.size && values[index] != null
        if (known && start < 0) start = index
        if (!known && start >= 0) {
            runs += curveRun(start, values.subList(start, index).map { checkNotNull(it) })
            start = -1
        }
    }
    return runs
}

private fun curveRun(
    firstIndex: Int,
    ys: List<Float>,
): CurveRun {
    val tangents = monotoneTangents(ys)
    val segments =
        (0 until ys.size - 1).map { k ->
            CurveSegment(
                startIndex = firstIndex + k,
                y0 = ys[k],
                control1 = ys[k] + tangents[k] * THIRD,
                control2 = ys[k + 1] - tangents[k + 1] * THIRD,
                y1 = ys[k + 1],
            )
        }
    return CurveRun(firstIndex, ys, segments)
}

/**
 * The y-scale of the curve: the min…max of the known values, widened symmetrically to at least [minSpan] so that small
 * changes do not look dramatic. `null` when nothing is known.
 */
internal fun curveScale(
    values: List<Double?>,
    minSpan: Double = MIN_CURVE_SPAN_CELSIUS,
): ClosedFloatingPointRange<Double>? {
    val known = values.filterNotNull()
    val min = known.minOrNull()
    val max = known.maxOrNull()
    return when {
        min == null || max == null -> null
        max - min >= minSpan -> min..max
        else -> ((min + max) / 2).let { middle -> (middle - minSpan / 2)..(middle + minSpan / 2) }
    }
}

/** Position of [value] on [scale] from 0 (bottom) to 1 (top). */
internal fun ClosedFloatingPointRange<Double>.fraction(value: Double): Float =
    ((value - start) / (endInclusive - start)).toFloat().coerceIn(0f, 1f)

/** Height of a precipitation bar: [probability] % of [band], at least [minimum] for 1–4 %, none for 0 % (§6.1). */
internal fun precipitationBarHeight(
    probability: Int,
    band: Float,
    minimum: Float,
): Float {
    if (probability <= 0) return 0f
    return maxOf(band * probability.coerceAtMost(PERCENT) / PERCENT.toFloat(), minimum)
}

private const val PERCENT = 100
