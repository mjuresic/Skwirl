package com.mobile.skwirl.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

// Rain, storm and snow painters for WeatherSceneFrame. Positions are pure functions of the fixed particles and time t.

internal fun DrawScope.drawRain(
    p: WeatherParticles,
    ink: SceneInk,
    t: Float,
    envelope: Float,
    intensity: Float,
) {
    val n = particleCount(RAIN_MIN, RAIN_MAX, intensity)
    val unit = 1.dp.toPx()
    val travel = size.height + RAIN_LENGTH_MAX_DP * unit
    for (i in 0 until n) {
        val length = (RAIN_LENGTH_MIN_DP + (RAIN_LENGTH_MAX_DP - RAIN_LENGTH_MIN_DP) * p.size[i]) * unit
        val fall = (RAIN_SPEED_MIN + RAIN_SPEED_RANGE * p.speed[i]) * t * unit
        val y = fract(p.y[i] + fall / travel) * travel - length
        val x = p.x[i] * (size.width + RAIN_SLANT * travel) - RAIN_SLANT * (y + length)
        drawLine(
            color = ink.streak,
            start = Offset(x, y),
            end = Offset(x - RAIN_SLANT * length, y + length),
            strokeWidth = RAIN_STROKE_DP * unit,
            cap = StrokeCap.Round,
            alpha = RAIN_ALPHA * envelope * (RAIN_ALPHA_FLOOR + (1f - RAIN_ALPHA_FLOOR) * p.phase[i]),
        )
    }
}

internal fun DrawScope.drawStorm(
    p: WeatherParticles,
    ink: SceneInk,
    t: Float,
    envelope: Float,
) {
    drawRain(p, ink, t, envelope, intensity = 1f)
    val flash = lightning(t)
    if (flash > 0f) drawRect(Color.White, alpha = FLASH_ALPHA * flash * envelope)
}

/** Two short flickers, the second brighter, then calm: 0..1. */
internal fun lightning(t: Float): Float = maxOf(flicker(t, FLASH_1_AT) * FLASH_1_STRENGTH, flicker(t, FLASH_2_AT))

private fun flicker(
    t: Float,
    at: Float,
): Float {
    val d = (t - at) / FLASH_WIDTH
    return if (d < 0f || d > 1f) 0f else sin(PI.toFloat() * d)
}

internal fun DrawScope.drawSnow(
    p: WeatherParticles,
    ink: SceneInk,
    t: Float,
    envelope: Float,
    intensity: Float,
) {
    val n = particleCount(SNOW_MIN, SNOW_MAX, intensity)
    val unit = 1.dp.toPx()
    val travel = size.height + SNOW_RADIUS_MAX_DP * 2 * unit
    for (i in 0 until n) {
        val radius = (SNOW_RADIUS_MIN_DP + (SNOW_RADIUS_MAX_DP - SNOW_RADIUS_MIN_DP) * p.size[i]) * unit
        // Bigger flakes are nearer: they fall faster.
        val fall = (SNOW_SPEED_MIN + SNOW_SPEED_RANGE * p.size[i]) * t * unit
        val y = fract(p.y[i] + fall / travel) * travel - radius
        val sway = sin(TWO_PI * (p.phase[i] + t * (SNOW_SWAY_HZ_MIN + SNOW_SWAY_HZ_RANGE * p.speed[i])))
        val centre = Offset(p.x[i] * size.width + sway * SNOW_SWAY_DP * unit, y)
        drawCircle(Color.White, radius, centre, alpha = SNOW_ALPHA * envelope)
        // A faint rim keeps a white flake visible on a pale snow sky.
        drawCircle(ink.streak, radius, centre, alpha = SNOW_RIM_ALPHA * envelope, style = rimStroke)
    }
}

private val rimStroke = Stroke(width = 1f)

private const val RAIN_MIN = 40
private const val RAIN_MAX = 110
private const val RAIN_LENGTH_MIN_DP = 12f
private const val RAIN_LENGTH_MAX_DP = 26f
private const val RAIN_SPEED_MIN = 520f
private const val RAIN_SPEED_RANGE = 380f
private const val RAIN_SLANT = 0.22f
private const val RAIN_STROKE_DP = 1.4f
private const val RAIN_ALPHA = 0.55f
private const val RAIN_ALPHA_FLOOR = 0.45f

private const val FLASH_ALPHA = 0.22f
private const val FLASH_1_AT = 1.3f
private const val FLASH_2_AT = 1.62f
private const val FLASH_WIDTH = 0.18f
private const val FLASH_1_STRENGTH = 0.55f

private const val SNOW_MIN = 35
private const val SNOW_MAX = 90
private const val SNOW_RADIUS_MIN_DP = 1.6f
private const val SNOW_RADIUS_MAX_DP = 3.8f
private const val SNOW_SPEED_MIN = 28f
private const val SNOW_SPEED_RANGE = 46f
private const val SNOW_SWAY_DP = 14f
private const val SNOW_SWAY_HZ_MIN = 0.18f
private const val SNOW_SWAY_HZ_RANGE = 0.22f
private const val SNOW_ALPHA = 0.92f
private const val SNOW_RIM_ALPHA = 0.25f
