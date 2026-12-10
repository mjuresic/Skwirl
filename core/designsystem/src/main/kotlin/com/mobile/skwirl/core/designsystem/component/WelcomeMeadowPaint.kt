package com.mobile.skwirl.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.AtmosphereColors
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.IllustrationColors
import kotlin.math.abs
import kotlin.math.sin

/** The meadow's colours: illustration paint plus the clear sky of the same daypart. */
internal class MeadowPaint(
    val ink: IllustrationColors,
    val sky: AtmosphereColors,
)

/** Something placed in the scene: fractions of the scene's width and height, and a radius or width [r] in dp. */
internal class Placed(
    val x: Float,
    val y: Float,
    val r: Float,
)

/** Hills, moon and cloud shapes for one scene size, built once in `drawWithCache`. */
internal class MeadowShapes(
    val size: Size,
    val density: Float,
) {
    val farHill = hill(left = FAR_LEFT, crestA = FAR_CREST_A, crestB = FAR_CREST_B, right = FAR_RIGHT)
    val nearHill = hill(left = NEAR_LEFT, crestA = HILL_CREST, crestB = HILL_CREST, right = NEAR_RIGHT)
    val shade = hill(left = SHADE_LEFT, crestA = SHADE_CREST, crestB = SHADE_CREST, right = SHADE_RIGHT)
    val cloud = cloudPath()
    val moon: Path =
        run {
            val r = MOON.r * density
            val centre = Offset(MOON.x * size.width, MOON.y * size.height)
            val disc = Path().apply { addOval(Rect(centre, r)) }
            val bite = Path().apply { addOval(Rect(centre + Offset(r * MOON_BITE_DX, -r * MOON_BITE_DY), r)) }
            Path.combine(PathOperation.Difference, disc, bite)
        }

    /** A hill from the left edge to the right edge with two crest controls, closed along the bottom. */
    private fun hill(
        left: Float,
        crestA: Float,
        crestB: Float,
        right: Float,
    ) = Path().apply {
        val w = size.width
        val h = size.height
        moveTo(0f, left * h)
        cubicTo(w * CREST_A_X, crestA * h, w * CREST_B_X, crestB * h, w, right * h)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }

    /** The near hill's top at [x] (fraction of width), in px: the same cubic, using x as its parameter. */
    fun nearHillTop(x: Float): Float {
        val u = 1f - x
        val y =
            u * u * u * NEAR_LEFT + CUBIC_WEIGHT * u * u * x * HILL_CREST + CUBIC_WEIGHT * u * x * x * HILL_CREST + x * x * x * NEAR_RIGHT
        return y * size.height
    }
}

/** The whole meadow at time [t]; at rest from `WELCOME_MEADOW_SECONDS` on. */
internal fun DrawScope.drawMeadow(
    paint: MeadowPaint,
    shapes: MeadowShapes,
    t: Float,
) {
    val ink = paint.ink
    drawRect(Brush.verticalGradient(0f to paint.sky.top, 1f to paint.sky.mid))
    if (ink.daypart == Daypart.DAY) drawSunAndClouds(paint, shapes, t) else drawMoonAndStars(ink, shapes, t)
    drawPath(shapes.farHill, ink.hillFar)
    drawOak(ink)
    drawPath(shapes.nearHill, ink.hillNear)
    drawPath(shapes.shade, ink.hillShade)
    TUFTS.forEach { drawTuft(ink, shapes, it) }
    RESTING_ACORNS.forEach { drawAcorn(ink, Offset(it * size.width, shapes.nearHillTop(it)), 0f) }
    val landing = Offset(FALLING_ACORN_X * size.width, shapes.nearHillTop(FALLING_ACORN_X))
    val lift = meadowAcornHeight(t, fall = landing.y + ACORN_START_DP.dp.toPx(), bounce = ACORN_BOUNCE_DP.dp.toPx())
    drawAcorn(ink, landing - Offset(0f, lift), meadowAcornSpin(t))
}

private fun DrawScope.drawSunAndClouds(
    paint: MeadowPaint,
    shapes: MeadowShapes,
    t: Float,
) {
    val centre = Offset(SUN.x * size.width, SUN.y * size.height)
    val swell = 1f + meadowPulse(t) * SUN_SWELL
    paint.sky.glow?.let { glow ->
        val reach = SUN_GLOW_DP.dp.toPx()
        drawCircle(Brush.radialGradient(listOf(glow, glow.copy(alpha = 0f)), centre, reach), reach, centre)
    }
    drawCircle(paint.ink.sunGlow, SUN.r.dp.toPx() * SUN_HALO * swell, centre)
    drawCircle(paint.ink.sun, SUN.r.dp.toPx(), centre)
    val drift = meadowDrift(t) * CLOUD_DRIFT_DP.dp.toPx()
    CLOUDS.forEachIndexed { i, cloud -> drawCloud(paint.ink, shapes, cloud, if (i % 2 == 0) -drift else drift) }
}

private fun DrawScope.drawMoonAndStars(
    ink: IllustrationColors,
    shapes: MeadowShapes,
    t: Float,
) {
    val twinkle = meadowPulse(t)
    STARS.forEachIndexed { i, star ->
        val flicker = abs(sin(TWINKLES * meadowPulse(t) + i))
        val alpha = 1f - TWINKLE_DEPTH * twinkle * flicker
        drawCircle(ink.star.copy(alpha = alpha), star.r.dp.toPx(), Offset(star.x * size.width, star.y * size.height))
    }
    drawPath(shapes.moon, ink.moon)
    drawCloud(ink, shapes, CLOUDS.first(), -meadowDrift(t) * CLOUD_DRIFT_DP.dp.toPx())
}

private fun DrawScope.drawCloud(
    ink: IllustrationColors,
    shapes: MeadowShapes,
    at: Placed,
    dx: Float,
) {
    val k = at.r.dp.toPx() / CLOUD_DESIGN_WIDTH
    translate(at.x * size.width + dx, at.y * size.height) {
        scale(k, k, pivot = Offset.Zero) { drawPath(shapes.cloud, ink.cloud) }
    }
}

private fun DrawScope.drawOak(ink: IllustrationColors) {
    val x = OAK_X * size.width
    val ground = OAK_GROUND * size.height
    val trunkW = OAK_TRUNK_DP.dp.toPx()
    val crown = Offset(x, ground - OAK_HEIGHT_DP.dp.toPx())
    drawLine(ink.oakTrunk, Offset(x, ground), crown, trunkW, StrokeCap.Round)
    OAK_CROWN.forEach { drawCircle(ink.oakLeaves, it.r.dp.toPx(), crown + Offset(it.x.dp.toPx(), it.y.dp.toPx())) }
}

private fun DrawScope.drawTuft(
    ink: IllustrationColors,
    shapes: MeadowShapes,
    x: Float,
) {
    val base = Offset(x * size.width, shapes.nearHillTop(x) + TUFT_SINK_DP.dp.toPx())
    val h = TUFT_DP.dp.toPx()
    val stroke = TUFT_STROKE_DP.dp.toPx()
    drawLine(ink.grass, base, base + Offset(-h * TUFT_SPREAD, -h * TUFT_SIDE), stroke, StrokeCap.Round)
    drawLine(ink.grass, base, base + Offset(0f, -h), stroke, StrokeCap.Round)
    drawLine(ink.grass, base, base + Offset(h * TUFT_SPREAD, -h * TUFT_SIDE), stroke, StrokeCap.Round)
}

/** An acorn standing with its base at [base], turned by [degrees]. */
private fun DrawScope.drawAcorn(
    ink: IllustrationColors,
    base: Offset,
    degrees: Float,
) {
    val w = ACORN_W_DP.dp.toPx()
    val h = ACORN_H_DP.dp.toPx()
    val centre = base - Offset(0f, h / 2)
    rotate(degrees, centre) {
        drawOval(ink.acornNut, Offset(centre.x - w / 2, centre.y - h / 2), Size(w, h))
        val cap = Size(w * ACORN_CAP_W, h * ACORN_CAP_H)
        val capTopLeft = Offset(centre.x - cap.width / 2, centre.y - h / 2 - cap.height * ACORN_CAP_SINK)
        drawArc(ink.acornCap, ACORN_CAP_START, ACORN_CAP_SWEEP, useCenter = true, topLeft = capTopLeft, size = cap)
        val stalkTop = Offset(centre.x + w * ACORN_STALK_DX, centre.y - h / 2 - cap.height / 2)
        drawLine(ink.acornCap, stalkTop + Offset(0f, cap.height * ACORN_STALK_LENGTH), stalkTop, ACORN_STALK_DP.dp.toPx(), StrokeCap.Round)
    }
}

// Hills, as fractions of the scene height. HILL_CREST is where the mascot stands (WelcomeMeadow.MASCOT_LIFT).
private const val CREST_A_X = 0.3f
private const val CREST_B_X = 0.7f
private const val FAR_LEFT = 0.64f
private const val FAR_CREST_A = 0.46f
private const val FAR_CREST_B = 0.58f
private const val FAR_RIGHT = 0.6f
internal const val HILL_CREST = 0.7f
private const val NEAR_LEFT = 0.86f

/** The binomial weight of a cubic Bézier's middle terms. */
private const val CUBIC_WEIGHT = 3
private const val NEAR_RIGHT = 0.84f
private const val SHADE_LEFT = 0.95f
private const val SHADE_CREST = 0.88f
private const val SHADE_RIGHT = 0.93f

private val SUN = Placed(x = 0.84f, y = 0.2f, r = 17f)
private const val SUN_HALO = 1.7f
private const val SUN_SWELL = 0.12f
private const val SUN_GLOW_DP = 96f
private val MOON = Placed(x = 0.84f, y = 0.2f, r = 15f)
private const val MOON_BITE_DX = 0.45f
private const val MOON_BITE_DY = 0.2f
private val CLOUDS = listOf(Placed(x = 0.06f, y = 0.1f, r = 64f), Placed(x = 0.7f, y = 0.42f, r = 40f))
private const val CLOUD_DESIGN_WIDTH = 120f
private const val CLOUD_DRIFT_DP = 28f
private val STARS =
    listOf(
        Placed(x = 0.08f, y = 0.14f, r = 1.6f),
        Placed(x = 0.26f, y = 0.06f, r = 1.2f),
        Placed(x = 0.4f, y = 0.2f, r = 1.8f),
        Placed(x = 0.6f, y = 0.08f, r = 1.3f),
        Placed(x = 0.68f, y = 0.34f, r = 1.1f),
        Placed(x = 0.94f, y = 0.44f, r = 1.4f),
        Placed(x = 0.16f, y = 0.38f, r = 1.2f),
    )
private const val TWINKLES = 9f
private const val TWINKLE_DEPTH = 0.7f

private const val OAK_X = 0.15f
private const val OAK_GROUND = 0.59f
private const val OAK_HEIGHT_DP = 34f
private const val OAK_TRUNK_DP = 6f
private val OAK_CROWN =
    listOf(Placed(x = 0f, y = -6f, r = 18f), Placed(x = -15f, y = 4f, r = 13f), Placed(x = 15f, y = 5f, r = 14f))

@Suppress("MagicNumber") // Positions across the scene width.
private val TUFTS = floatArrayOf(0.08f, 0.36f, 0.62f, 0.92f)
private const val TUFT_DP = 9f
private const val TUFT_STROKE_DP = 2f
private const val TUFT_SINK_DP = 3f
private const val TUFT_SPREAD = 0.45f
private const val TUFT_SIDE = 0.75f

@Suppress("MagicNumber") // Positions across the scene width.
private val RESTING_ACORNS = floatArrayOf(0.22f, 0.29f)
private const val FALLING_ACORN_X = 0.78f
private const val ACORN_START_DP = 24f
private const val ACORN_BOUNCE_DP = 10f
private const val ACORN_W_DP = 10f
private const val ACORN_H_DP = 12f
private const val ACORN_CAP_W = 1.3f
private const val ACORN_CAP_H = 0.75f
private const val ACORN_CAP_START = 180f
private const val ACORN_CAP_SWEEP = 180f
private const val ACORN_CAP_SINK = 0.25f
private const val ACORN_STALK_LENGTH = 1f / 3f
private const val ACORN_STALK_DX = 0.08f
private const val ACORN_STALK_DP = 2f
