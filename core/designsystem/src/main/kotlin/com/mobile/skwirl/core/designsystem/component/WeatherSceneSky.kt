package com.mobile.skwirl.core.designsystem.component

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

// Scene dispatch and the dry-sky painters (stars, clouds, sun, wind) for WeatherSceneFrame.

internal fun DrawScope.drawScene(
    spec: WeatherSceneSpec,
    p: WeatherParticles,
    ink: SceneInk,
    t: Float,
    envelope: Float,
) {
    when (spec.scene) {
        WeatherScene.NONE -> Unit
        WeatherScene.SUN -> drawSun(t, envelope)
        WeatherScene.STARS -> drawStars(p, t, envelope)
        WeatherScene.CLOUDS -> drawClouds(p, ink, t, envelope)
        WeatherScene.RAIN -> drawRain(p, ink, t, envelope, spec.intensity)
        WeatherScene.STORM -> drawStorm(p, ink, t, envelope)
        WeatherScene.SNOW -> drawSnow(p, ink, t, envelope, spec.intensity)
        WeatherScene.WIND -> drawWind(p, ink, t, envelope, spec.intensity)
    }
}

private fun DrawScope.drawStars(
    p: WeatherParticles,
    t: Float,
    envelope: Float,
) {
    val unit = 1.dp.toPx()
    val band = minOf(size.height, STAR_BAND_DP * unit)
    for (i in 0 until STAR_COUNT) {
        val twinkle = (1f + sin(TWO_PI * (p.phase[i] + t * (STAR_HZ_MIN + STAR_HZ_RANGE * p.speed[i])))) / 2f
        val radius = (STAR_RADIUS_MIN_DP + STAR_RADIUS_RANGE_DP * p.size[i]) * unit
        drawCircle(
            color = Color.White,
            radius = radius,
            center = Offset(p.x[i] * size.width, p.y[i] * band),
            alpha = envelope * (STAR_ALPHA_FLOOR + (1f - STAR_ALPHA_FLOOR) * twinkle),
        )
    }
}

private fun DrawScope.drawClouds(
    p: WeatherParticles,
    ink: SceneInk,
    t: Float,
    envelope: Float,
) {
    val unit = 1.dp.toPx()
    val span = size.width + CLOUD_WIDTH_DP * unit * 2
    for (i in 0 until CLOUD_COUNT) {
        val scale = (CLOUD_SCALE_MIN + CLOUD_SCALE_RANGE * p.size[i]) * unit
        val drift = (CLOUD_SPEED_MIN + CLOUD_SPEED_RANGE * p.speed[i]) * t * unit
        val x = fract(p.x[i] + drift / span) * span - CLOUD_WIDTH_DP * unit
        val y = (CLOUD_TOP_DP + CLOUD_BAND_DP * p.y[i]) * unit
        translate(x, y) {
            scale(scale, pivot = Offset.Zero) { drawPath(ink.cloud, Color.White, alpha = CLOUD_ALPHA * envelope) }
        }
    }
}

/**
 * A cloud of three puffs on a rounded base, in design units (about 120 × 50). One unioned outline, so the translucent
 * fill has an even alpha with no darker rings where the puffs overlap. Built once per layer size in `drawWithCache`.
 */
internal fun cloudPath(): Path {
    fun puff(
        x: Float,
        y: Float,
        r: Float,
    ) = Path().apply { addOval(Rect(Offset(x, y), r)) }
    val base =
        Path().apply {
            addRoundRect(
                RoundRect(
                    Rect(Offset(CLOUD_BASE_X, CLOUD_BASE_Y), Size(CLOUD_BASE_WIDTH, CLOUD_BASE_HEIGHT)),
                    CornerRadius(CLOUD_BASE_HEIGHT / 2),
                ),
            )
        }
    val puffs =
        Path.combine(
            PathOperation.Union,
            Path.combine(PathOperation.Union, puff(PUFF_LEFT_X, PUFF_LEFT_Y, PUFF_LEFT_R), puff(PUFF_MID_X, PUFF_MID_Y, PUFF_MID_R)),
            puff(PUFF_RIGHT_X, PUFF_RIGHT_Y, PUFF_RIGHT_R),
        )
    return Path.combine(PathOperation.Union, puffs, base)
}

private fun DrawScope.drawSun(
    t: Float,
    envelope: Float,
) {
    val unit = 1.dp.toPx()
    // Around the atmosphere's own glow (top end corner), which stays the sun's body.
    val centre = Offset(size.width * SUN_X, minOf(size.height * SUN_Y_FRACTION, SUN_Y_DP * unit))
    val turn = t * SUN_DEGREES_PER_SECOND
    val pulse = (1f + sin(TWO_PI * t / SUN_PULSE_SECONDS)) / 2f
    rotate(turn, pivot = centre) {
        for (i in 0 until SUN_RAYS) {
            val angle = TWO_PI * i / SUN_RAYS
            val long = if (i % 2 == 0) 1f else SUN_SHORT_RAY
            val inner = SUN_RAY_INNER_DP * unit
            val outer = inner + (SUN_RAY_LENGTH_DP + SUN_RAY_PULSE_DP * pulse) * long * unit
            val dx = cos(angle)
            val dy = sin(angle)
            drawLine(
                color = SunWarm,
                start = Offset(centre.x + dx * inner, centre.y + dy * inner),
                end = Offset(centre.x + dx * outer, centre.y + dy * outer),
                strokeWidth = SUN_RAY_STROKE_DP * unit,
                cap = StrokeCap.Round,
                alpha = SUN_RAY_ALPHA * envelope,
            )
        }
    }
}

private fun DrawScope.drawWind(
    p: WeatherParticles,
    ink: SceneInk,
    t: Float,
    envelope: Float,
    intensity: Float,
) {
    val unit = 1.dp.toPx()
    val band = minOf(size.height, WIND_BAND_DP * unit)
    val pace = WIND_PACE_MIN + WIND_PACE_RANGE * intensity.coerceIn(0f, 1f)
    val streakSpan = size.width + WIND_STREAK_MAX_DP * unit * 2
    for (i in 0 until WIND_STREAKS) {
        val length = (WIND_STREAK_MIN_DP + (WIND_STREAK_MAX_DP - WIND_STREAK_MIN_DP) * p.size[i]) * unit
        val run = (WIND_STREAK_SPEED_MIN + WIND_STREAK_SPEED_RANGE * p.speed[i]) * pace * t * unit
        val x = fract(p.x[i] + run / streakSpan) * streakSpan - length
        val y = p.y[i] * band
        drawLine(
            color = ink.streak,
            start = Offset(x, y),
            end = Offset(x + length, y),
            strokeWidth = WIND_STREAK_STROKE_DP * unit,
            cap = StrokeCap.Round,
            alpha = WIND_STREAK_ALPHA * envelope,
        )
    }
    val leafMargin = LEAF_LENGTH_DP * unit * 2
    val leafSpan = size.width + leafMargin * 2
    for (i in 0 until WIND_LEAVES) {
        val j = MAX_PARTICLES - 1 - i
        val run = (LEAF_SPEED_MIN + LEAF_SPEED_RANGE * p.speed[j]) * pace * t * unit
        val x = fract(p.x[j] + run / leafSpan) * leafSpan - leafMargin
        val bob = sin(TWO_PI * (p.phase[j] + t * LEAF_BOB_HZ)) * LEAF_BOB_DP * unit
        val y = (LEAF_TOP_FRACTION + LEAF_BAND_FRACTION * p.y[j]) * band + bob
        val spin = (p.phase[j] * FULL_TURN_DEGREES) + t * (LEAF_SPIN_MIN + LEAF_SPIN_RANGE * p.size[j]) * pace
        translate(x, y) {
            rotate(spin, pivot = Offset.Zero) { drawPath(ink.leaf, ink.accent, alpha = LEAF_ALPHA * envelope) }
        }
    }
}

/** A simple leaf: two arcs meeting at the tips, centred on the origin, [length] px long. */
internal fun leafPath(length: Float): Path =
    Path().apply {
        val half = length / 2
        val belly = length * LEAF_WIDTH
        moveTo(-half, 0f)
        quadraticTo(0f, -belly, half, 0f)
        quadraticTo(0f, belly, -half, 0f)
        close()
    }

private const val SUN_WARM_ARGB = 0xFFFFD27A
private val SunWarm = Color(SUN_WARM_ARGB)
private const val FULL_TURN_DEGREES = 360f

// Puff centres and radii, in cloud design units.
private const val PUFF_LEFT_X = 30f
private const val PUFF_LEFT_Y = 26f
private const val PUFF_LEFT_R = 22f
private const val PUFF_MID_X = 60f
private const val PUFF_MID_Y = 18f
private const val PUFF_MID_R = 30f
private const val PUFF_RIGHT_X = 90f
private const val PUFF_RIGHT_Y = 28f
private const val PUFF_RIGHT_R = 20f
private const val CLOUD_BASE_X = 14f
private const val CLOUD_BASE_Y = 24f
private const val CLOUD_BASE_WIDTH = 94f
private const val CLOUD_BASE_HEIGHT = 24f

private const val STAR_COUNT = 34
private const val STAR_BAND_DP = 320f
private const val STAR_RADIUS_MIN_DP = 0.8f
private const val STAR_RADIUS_RANGE_DP = 1.2f
private const val STAR_HZ_MIN = 0.4f
private const val STAR_HZ_RANGE = 0.8f
private const val STAR_ALPHA_FLOOR = 0.25f

private const val CLOUD_COUNT = 4
private const val CLOUD_WIDTH_DP = 120f
private const val CLOUD_TOP_DP = 40f
private const val CLOUD_BAND_DP = 220f
private const val CLOUD_SCALE_MIN = 0.7f
private const val CLOUD_SCALE_RANGE = 0.8f
private const val CLOUD_SPEED_MIN = 10f
private const val CLOUD_SPEED_RANGE = 14f
private const val CLOUD_ALPHA = 0.22f

private const val SUN_X = 0.82f
private const val SUN_Y_FRACTION = 0.2f
private const val SUN_Y_DP = 150f
private const val SUN_DEGREES_PER_SECOND = 7f
private const val SUN_PULSE_SECONDS = 2.4f
private const val SUN_RAYS = 12
private const val SUN_SHORT_RAY = 0.6f
private const val SUN_RAY_INNER_DP = 46f
private const val SUN_RAY_LENGTH_DP = 26f
private const val SUN_RAY_PULSE_DP = 6f
private const val SUN_RAY_STROKE_DP = 3f
private const val SUN_RAY_ALPHA = 0.6f

private const val WIND_BAND_DP = 420f
private const val WIND_PACE_MIN = 0.8f
private const val WIND_PACE_RANGE = 0.6f
private const val WIND_STREAKS = 14
private const val WIND_STREAK_MIN_DP = 28f
private const val WIND_STREAK_MAX_DP = 84f
private const val WIND_STREAK_SPEED_MIN = 180f
private const val WIND_STREAK_SPEED_RANGE = 160f
private const val WIND_STREAK_STROKE_DP = 1.5f
private const val WIND_STREAK_ALPHA = 0.4f
private const val WIND_LEAVES = 7
internal const val LEAF_LENGTH_DP = 14f
private const val LEAF_WIDTH = 0.42f
private const val LEAF_SPEED_MIN = 110f
private const val LEAF_SPEED_RANGE = 90f
private const val LEAF_BOB_HZ = 0.7f
private const val LEAF_BOB_DP = 18f
private const val LEAF_TOP_FRACTION = 0.15f
private const val LEAF_BAND_FRACTION = 0.75f
private const val LEAF_SPIN_MIN = 120f
private const val LEAF_SPIN_RANGE = 160f
private const val LEAF_ALPHA = 0.9f
