package com.mobile.skwirl.splash

import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.R
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import com.mobile.skwirl.core.designsystem.R as DesignR

/** Test seam: instrumented tests turn the intro off so it never sits over the screen under test. */
object LaunchIntroSwitch {
    @Volatile
    var enabled: Boolean = true
}

internal const val LAUNCH_INTRO_TAG = "launch_intro"

/**
 * V-005: the launch intro over the app. It starts when [play] turns true, which MainActivity does when the platform
 * splash hands over (so the intro never runs hidden under a slow splash, and a launch without a splash has no intro),
 * and plays once. The squirrel hops across the sky the splash leaves behind and its paw prints become the "SKWIRL"
 * wordmark ([IntroTimeline]). About 2.3 s, under the
 * 5 s of WCAG 2.2.2, and a tap anywhere skips to the end. The app composes and loads underneath from the first frame.
 *
 * Not shown under reduced motion or with touch exploration (TalkBack) on: the intro is decorative and would only
 * hold up the content. It has no semantics.
 */
@Composable
internal fun LaunchIntro(
    play: Boolean,
    modifier: Modifier = Modifier,
) {
    var done by remember { mutableStateOf(!LaunchIntroSwitch.enabled) }
    val context = LocalContext.current
    val touchExploration =
        remember(context) { context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true }
    val allowed = !SkwirlTheme.motion.reduced && !touchExploration
    // Once ruled out, it stays out: it never starts late, and it stops if reduced motion is turned on part-way.
    LaunchedEffect(allowed) { if (!allowed) done = true }
    if (play && !done && allowed) LaunchIntroScene(onFinish = { done = true }, modifier = modifier)
}

@Composable
internal fun LaunchIntroScene(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Frame-stepped, not wall-clock: each frame moves the choreography by at most MAX_FRAME_STEP, so a start-up
    // hitch (the app composing underneath) pauses the intro for a moment instead of skipping half of it.
    var time by remember { mutableFloatStateOf(0f) }
    val finish by rememberUpdatedState(onFinish)
    LaunchedEffect(Unit) {
        var last = withFrameMillis { it }
        while (time < IntroTimeline.TOTAL) {
            val now = withFrameMillis { it }
            time = (time + (now - last).coerceAtMost(MAX_FRAME_STEP)).coerceAtMost(IntroTimeline.TOTAL)
            last = now
        }
        finish()
    }
    val paint =
        IntroPaint(
            sky = colorResource(R.color.splash_background),
            letter = colorResource(R.color.intro_letter),
            edge = colorResource(R.color.intro_letter_edge),
            track = colorResource(R.color.intro_track),
            swoosh = colorResource(R.color.intro_swoosh),
            sparkle = colorResource(R.color.intro_sparkle),
        )
    val squirrel = painterResource(DesignR.drawable.skwirl_mascot_welcome)
    val glyphs = remember { WordmarkGlyphs.letters.map { PathParser().parsePathString(it.pathData).toPath() } }
    Canvas(
        modifier
            .fillMaxSize()
            .clearAndSetSemantics { testTag = LAUNCH_INTRO_TAG }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    // Skip: every letter is already up at SKIP_TO, and the normal exit plays from there.
                    if (time < IntroTimeline.SKIP_TO) time = IntroTimeline.SKIP_TO
                }
            }.graphicsLayer { alpha = 1f - ExitFade.transform(IntroTimeline.exit(time)) },
    ) {
        drawIntro(time, IntroLayout(size, 360.dp.toPx()), paint, glyphs, squirrel)
    }
}

internal class IntroPaint(
    val sky: Color,
    val letter: Color,
    val edge: Color,
    val track: Color,
    val swoosh: Color,
    val sparkle: Color,
)

/** Where things sit for a canvas [size]: the word is centred a little above the middle, at most [maxWordPx] wide. */
internal class IntroLayout(
    val size: Size,
    maxWordPx: Float,
) {
    val wordWidth = min(size.width * WORD_FRACTION, maxWordPx)
    val unit = wordWidth / WordmarkGlyphs.WIDTH
    val cap = WordmarkGlyphs.CAP_HEIGHT * unit
    val left = (size.width - wordWidth) / 2
    val baseline = size.height * WORD_CENTRE + cap / 2
    val squirrelHeight = cap * SQUIRREL_CAPS
    val squirrelWidth = squirrelHeight * MASCOT_ASPECT

    fun letterCentre(index: Int): Float = WordmarkGlyphs.letters[index].let { left + (it.left + it.width / 2) * unit }

    /** Squirrel spot x: a letter, or just off either side of the screen. */
    fun spotX(spot: Int): Float =
        when (spot) {
            IntroTimeline.OFF_LEFT -> -squirrelWidth
            IntroTimeline.OFF_RIGHT -> size.width + squirrelWidth
            else -> letterCentre(spot)
        }

    private companion object {
        const val WORD_FRACTION = 0.8f
        const val WORD_CENTRE = 0.45f
        const val SQUIRREL_CAPS = 2.1f

        // The shared mascot pose canvas is 460 x 600 (docs/design/mascot/README.md).
        const val MASCOT_ASPECT = 460f / 600f
    }
}

internal fun DrawScope.drawIntro(
    t: Float,
    layout: IntroLayout,
    paint: IntroPaint,
    glyphs: List<Path>,
    squirrel: Painter,
) {
    drawRect(paint.sky)
    drawGlow(layout, IntroTimeline.swoosh(t))
    for (i in 0 until IntroTimeline.LETTERS) {
        val x = layout.letterCentre(i)
        val wiped = IntroTimeline.wipe((x - layout.left) / layout.wordWidth, t)
        drawTracks(x, layout, IntroTimeline.stamp(i, t), 1f - wiped, paint.track)
    }
    drawSwoosh(layout, IntroTimeline.swoosh(t), paint.swoosh)
    val grow = 1f + EXIT_GROW * ExitFade.transform(IntroTimeline.exit(t))
    withTransform({ scale(grow, grow, Offset(layout.size.width / 2, layout.baseline - layout.cap / 2)) }) {
        glyphs.forEachIndexed { i, path -> drawLetter(i, path, layout, IntroTimeline.pop(i, t), paint) }
    }
    for (i in 0 until IntroTimeline.LETTERS) drawPuff(layout.letterCentre(i), layout, IntroTimeline.puff(i, t), paint.letter)
    drawSparkle(layout, IntroTimeline.sparkle(t), paint.sparkle)
    IntroTimeline.hop(t)?.let { drawSquirrel(it, layout, squirrel) }
}

/** A soft light behind the word that blooms as the swoosh lands. */
private fun DrawScope.drawGlow(
    layout: IntroLayout,
    swoosh: Float,
) {
    val centre = Offset(layout.size.width / 2, layout.baseline - layout.cap / 2)
    val radius = layout.wordWidth * (GLOW_BASE + GLOW_BLOOM * swoosh)
    drawCircle(
        brush = Brush.radialGradient(listOf(Color.White.copy(alpha = GLOW_ALPHA), Color.Transparent), centre, radius),
        radius = radius,
        center = centre,
    )
}

/** The hind-foot pair under a letter: a pad and three toes each, stamped in with a little overshoot. */
private fun DrawScope.drawTracks(
    x: Float,
    layout: IntroLayout,
    stamp: Float,
    alpha: Float,
    color: Color,
) {
    if (stamp <= 0f || alpha <= 0f) return
    val cap = layout.cap
    val scale = STAMP_FROM + (1f - STAMP_FROM) * FastOutSlowInEasing.transform(stamp)
    val tint = color.copy(alpha = color.alpha * stamp * alpha)
    val y = layout.baseline + cap * TRACK_DROP
    for (side in listOf(-1f, 1f)) {
        val centre = Offset(x + side * cap * TRACK_GAP, y)
        withTransform({ scale(scale, scale, centre) }) {
            drawOval(tint, Offset(centre.x - cap * PAD_W / 2, centre.y - cap * PAD_H / 2), Size(cap * PAD_W, cap * PAD_H))
            for (toe in -1..1) {
                drawCircle(
                    tint,
                    cap * TOE_R,
                    Offset(
                        centre.x + toe * cap * TOE_SPREAD,
                        centre.y - cap * TOE_RISE + (toe * toe) * cap * TOE_DROP,
                    ),
                )
            }
        }
    }
}

/** The tail swoosh under the word: a long curve that ends in a curl, drawn on from left to right. */
private fun DrawScope.drawSwoosh(
    layout: IntroLayout,
    progress: Float,
    color: Color,
) {
    if (progress <= 0f) return
    val measure = PathMeasure().apply { setPath(swooshPath(layout), false) }
    val visible = Path()
    measure.getSegment(0f, measure.length * FastOutSlowInEasing.transform(progress), visible, true)
    drawPath(visible, color, style = Stroke(width = layout.cap * SWOOSH_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawLetter(
    index: Int,
    path: Path,
    layout: IntroLayout,
    pop: Float,
    paint: IntroPaint,
) {
    if (pop <= 0f) return
    val glyph = WordmarkGlyphs.letters[index]
    val grow = PopEasing.transform(pop)
    val settle = FastOutSlowInEasing.transform(pop)
    val tilt = REST_TILT[index] + (1f - settle) * WOBBLE * if (index % 2 == 0) -1f else 1f
    val anchor = Offset(layout.letterCentre(index), layout.baseline + REST_DROP[index] * layout.unit)
    withTransform({
        translate(anchor.x, anchor.y)
        rotate(tilt, Offset.Zero)
        scale(grow * layout.unit, grow * layout.unit, Offset.Zero)
        translate(-glyph.width / 2, -WordmarkGlyphs.CAP_HEIGHT)
    }) {
        withTransform({ translate(SHADOW_X, SHADOW_Y) }) { drawPath(path, paint.edge) }
        drawPath(path, paint.edge, style = Stroke(width = EDGE_WIDTH, join = StrokeJoin.Round))
        drawPath(path, paint.letter)
    }
}

/** Two little dust clouds kicked out sideways by a landing. */
private fun DrawScope.drawPuff(
    x: Float,
    layout: IntroLayout,
    puff: Float,
    color: Color,
) {
    if (puff <= 0f || puff >= 1f) return
    val cap = layout.cap
    val spread = FastOutSlowInEasing.transform(puff)
    val tint = color.copy(alpha = PUFF_ALPHA * (1f - puff))
    for (side in listOf(-1f, 1f)) {
        val centre = Offset(x + side * cap * (PUFF_NEAR + PUFF_FAR * spread), layout.baseline - cap * PUFF_RISE * spread)
        drawCircle(tint, cap * PUFF_R * (1f - PUFF_SHRINK * puff), centre)
        drawCircle(tint, cap * PUFF_R * SMALL_PUFF, centre + Offset(side * cap * PUFF_R, -cap * PUFF_R))
    }
}

/** A four-point twinkle at the tip of the swoosh: grows, turns a little and shrinks away. */
private fun DrawScope.drawSparkle(
    layout: IntroLayout,
    sparkle: Float,
    color: Color,
) {
    if (sparkle <= 0f || sparkle >= 1f) return
    val size = layout.cap * SPARKLE_SIZE * sin(PI * sparkle).toFloat()
    val centre = swooshTip(layout) + Offset(layout.cap * SPARKLE_DX, -layout.cap * SPARKLE_DY)
    val star =
        Path().apply {
            moveTo(0f, -1f)
            quadraticTo(0f, 0f, 1f, 0f)
            quadraticTo(0f, 0f, 0f, 1f)
            quadraticTo(0f, 0f, -1f, 0f)
            quadraticTo(0f, 0f, 0f, -1f)
            close()
        }
    withTransform({
        translate(centre.x, centre.y)
        rotate(SPARKLE_TURN * sparkle, Offset.Zero)
        scale(size, size, Offset.Zero)
    }) { drawPath(star, color) }
}

/** The mascot, feet first: squashes on landing, stretches and leans forward in the air along a parabola. */
private fun DrawScope.drawSquirrel(
    hop: Hop,
    layout: IntroLayout,
    painter: Painter,
) {
    val fromX = layout.spotX(hop.from)
    val toX = layout.spotX(hop.to)
    val exit = hop.to == IntroTimeline.OFF_RIGHT
    val arc = sin(PI * hop.air).toFloat()
    val x = fromX + (toX - fromX) * FastOutSlowInEasing.transform(hop.air)
    val height = layout.cap * if (exit) EXIT_HOP_CAPS else HOP_CAPS
    val feetY = layout.baseline - height * arc - if (exit) layout.cap * EXIT_RISE * hop.air else 0f
    val squash = if (hop.airborne) 0f else sin(PI * hop.contact).toFloat()
    val scaleX = 1f + SQUASH_X * squash - STRETCH_X * arc
    val scaleY = 1f - SQUASH_Y * squash + STRETCH_Y * arc
    val tilt = LEAN * arc
    val w = layout.squirrelWidth
    val h = layout.squirrelHeight
    withTransform({
        translate(x, feetY)
        rotate(tilt, Offset.Zero)
        scale(scaleX, scaleY, Offset.Zero)
        translate(-w / 2, -h * (1f - FEET_INSET))
    }) { with(painter) { draw(Size(w, h)) } }
}

// Longest step one frame may take, in ms: slow frames keep real time, a longer hitch counts as one slow frame.
private const val MAX_FRAME_STEP = 100L

/** Overshoots to about 1.15 and settles: the letters spring out of the ground. */
@Suppress("MagicNumber") // Bezier control points.
private val PopEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

@Suppress("MagicNumber") // Bezier control points.
private val ExitFade = CubicBezierEasing(0.4f, 0f, 1f, 1f)

// Letter rest pose, in degrees and glyph units: a bouncy, hand-set baseline.
@Suppress("MagicNumber") // One per letter.
private val REST_TILT = floatArrayOf(-5f, 3f, -2f, 4f, -3f, 5f)

@Suppress("MagicNumber") // One per letter.
private val REST_DROP = floatArrayOf(0f, -3f, 2f, -4f, 1f, -2f)
private const val WOBBLE = 16f
private const val SHADOW_X = 3f
private const val SHADOW_Y = 8f
private const val EDGE_WIDTH = 8f
private const val EXIT_GROW = 0.08f

// The rest are fractions of the cap height.
private const val TRACK_DROP = 0.2f
private const val TRACK_GAP = 0.11f
private const val PAD_W = 0.13f
private const val PAD_H = 0.11f
private const val TOE_R = 0.035f
private const val TOE_SPREAD = 0.055f
private const val TOE_RISE = 0.1f
private const val TOE_DROP = 0.025f
private const val STAMP_FROM = 1.5f
private const val SWOOSH_WIDTH = 0.13f
private const val GLOW_BASE = 0.45f
private const val GLOW_BLOOM = 0.2f
private const val GLOW_ALPHA = 0.22f
private const val PUFF_ALPHA = 0.85f
private const val PUFF_NEAR = 0.35f
private const val PUFF_FAR = 0.35f
private const val PUFF_RISE = 0.12f
private const val PUFF_R = 0.08f
private const val PUFF_SHRINK = 0.4f
private const val SMALL_PUFF = 0.6f
private const val SPARKLE_SIZE = 0.28f
private const val SPARKLE_DX = 0.1f
private const val SPARKLE_DY = 0.25f
private const val SPARKLE_TURN = 45f
private const val HOP_CAPS = 0.9f
private const val EXIT_HOP_CAPS = 1.6f
private const val EXIT_RISE = 1.2f
private const val SQUASH_X = 0.12f
private const val SQUASH_Y = 0.16f
private const val STRETCH_X = 0.04f
private const val STRETCH_Y = 0.07f
private const val LEAN = 12f

// Feet stand 8 px above the bottom of the 600 px pose canvas.
private const val FEET_INSET = 8f / 600f
