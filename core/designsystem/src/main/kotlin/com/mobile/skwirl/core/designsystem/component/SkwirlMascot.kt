package com.mobile.skwirl.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.R
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.isLargeFont
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val CompactMascotHeight = 480.dp

// Idle transforms pivot on the feet, so the mascot stays standing on whatever it stands on.
private val FeetCentre = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)

/** Width : height of every pose canvas (docs/design/mascot: 460 × 600 px, feet on a shared baseline). */
const val SKWIRL_MASCOT_ASPECT = 460f / 600f

/**
 * The official Skwirl mascot's poses (owner-approved sheets in docs/design/mascot/source). Which pose fits the weather
 * is decided by the feature (see `mascotPoseFor` in :feature:weather); the design system only draws it.
 */
enum class MascotPose {
    /** Waving hello: welcome, loading, calm or unknown weather. */
    WELCOME,
    SUNNY,
    WINDY,
    SNOW,
    ICE,
    CLOUDY,
    RAIN,
    HOT,
    COLD,
}

/** The transparent artwork of [this] pose. */
@DrawableRes
fun MascotPose.drawable(): Int =
    when (this) {
        MascotPose.WELCOME -> R.drawable.skwirl_mascot_welcome
        MascotPose.SUNNY -> R.drawable.skwirl_mascot_sunny
        MascotPose.WINDY -> R.drawable.skwirl_mascot_windy
        MascotPose.SNOW -> R.drawable.skwirl_mascot_snow
        MascotPose.ICE -> R.drawable.skwirl_mascot_ice
        MascotPose.CLOUDY -> R.drawable.skwirl_mascot_cloudy
        MascotPose.RAIN -> R.drawable.skwirl_mascot_rain
        MascotPose.HOT -> R.drawable.skwirl_mascot_hot
        MascotPose.COLD -> R.drawable.skwirl_mascot_cold
    }

/** Leave short viewports and large-text layouts to the message and actions. */
@Composable
@ReadOnlyComposable
fun hasSkwirlMascotRoom(availableHeight: Dp): Boolean = !isLargeFont() && availableHeight >= CompactMascotHeight

/**
 * One entrance per composition of the arrival. Remember above a lazy item so recycling it cannot restart the entrance.
 * If the layout hides the mark or reduced motion is enabled, settle immediately and stay settled when it reappears.
 */
@Composable
fun rememberSkwirlMascotEntrance(visible: Boolean): () -> Float {
    val motion = SkwirlTheme.motion
    val settleImmediately = !visible || motion.reduced
    val progress = remember { Animatable(if (settleImmediately) 1f else 0f) }
    LaunchedEffect(settleImmediately) {
        if (settleImmediately) {
            progress.snapTo(1f)
        } else if (progress.value < 1f) {
            progress.animateTo(1f, motion.enter())
        }
    }
    return remember(settleImmediately, progress) {
        { if (settleImmediately) 1f else progress.value }
    }
}

/**
 * The official mascot in [pose], [height] tall (width follows [SKWIRL_MASCOT_ASPECT]). Decorative: no semantics, so the
 * caller says in words whatever the pose shows.
 *
 * Motion, all in the draw layer under a fixed layout footprint (no recomposition per frame):
 * - [progress] is the entrance (fade and a short rise), see [rememberSkwirlMascotEntrance];
 * - a pose change crossfades (`motionStandard`);
 * - with [idle], each new pose plays a short pose-specific idle (breathe, sway, shiver) of [MASCOT_IDLE_MILLIS] (under
 *   5 s, WCAG 2.2.2) and then holds still. It pauses while off screen (and with the app in the background, when the frame
 *   clock stops) and is skipped under reduced motion.
 */
@Composable
fun SkwirlMascot(
    pose: MascotPose,
    height: Dp,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    idle: Boolean = true,
) {
    val rise = SkwirlTheme.spacing.space2
    val motion = SkwirlTheme.motion
    val idleState = rememberMascotIdle(pose, active = idle && !motion.reduced)
    Box(
        modifier =
            modifier
                .width(height * SKWIRL_MASCOT_ASPECT)
                .height(height)
                .onVisibilityChanged(minFractionVisible = 0f) { idleState.visible = it }
                .graphicsLayer {
                    val frame = progress()
                    alpha = frame
                    translationY = (1f - frame) * rise.toPx()
                },
    ) {
        Crossfade(targetState = pose, animationSpec = motion.standard(), label = "mascotPose") { shown ->
            Image(
                painter = painterResource(shown.drawable()),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier =
                    Modifier.fillMaxSize().graphicsLayer {
                        if (shown != idleState.pose) return@graphicsLayer
                        val t = idleState.phase.value
                        val envelope = mascotIdleEnvelope(t)
                        transformOrigin = FeetCentre
                        translationY = -mascotIdleBob(t) * envelope * MASCOT_BOB_DP.dp.toPx()
                        scaleY = 1f + mascotIdleBob(t) * envelope * MASCOT_BREATHE
                        rotationZ = mascotIdleSway(shown, t) * envelope
                        translationX = mascotIdleShiver(shown, t) * envelope * MASCOT_SHIVER_DP.dp.toPx()
                    },
            )
        }
    }
}

/** Total idle length per new pose. Under 5 s, so it needs no pause control (WCAG 2.2.2). */
const val MASCOT_IDLE_MILLIS = 4_800

/** Breaths per idle. */
internal const val MASCOT_IDLE_CYCLES = 2f
private const val MASCOT_BOB_DP = 3f
private const val MASCOT_BREATHE = 0.012f
private const val MASCOT_SHIVER_DP = 1.2f
private const val MASCOT_SWAY_DEGREES = 2.2f
private const val MASCOT_LEAN_DEGREES = 1.4f
private const val SHIVERS_PER_CYCLE = 7f

/** Fades the idle in and out over its whole length, so it starts and ends exactly at rest. */
internal fun mascotIdleEnvelope(t: Float): Float = sin(PI.toFloat() * (t / MASCOT_IDLE_CYCLES).coerceIn(0f, 1f))

/** 0 → 1 → 0 once per cycle: a breath. */
internal fun mascotIdleBob(t: Float): Float = (1f - cos(2f * PI.toFloat() * t)) / 2f

/** Degrees of lean: windy sways, welcome leans into the wave; other poses stay upright. */
internal fun mascotIdleSway(
    pose: MascotPose,
    t: Float,
): Float =
    when (pose) {
        MascotPose.WINDY -> MASCOT_SWAY_DEGREES * sin(2f * PI.toFloat() * t)
        MascotPose.WELCOME -> MASCOT_LEAN_DEGREES * sin(2f * PI.toFloat() * t)
        else -> 0f
    }

/** −1..1 horizontal shiver for the cold and icy poses, in short bursts at the start of each breath. */
internal fun mascotIdleShiver(
    pose: MascotPose,
    t: Float,
): Float {
    val inCycle = t - t.toInt()
    val shivers = (pose == MascotPose.COLD || pose == MascotPose.ICE) && inCycle <= SHIVER_BURST
    return if (shivers) sin(2f * PI.toFloat() * SHIVERS_PER_CYCLE * t) * sin(PI.toFloat() * inCycle / SHIVER_BURST) else 0f
}

private const val SHIVER_BURST = 0.3f

/**
 * Idle phase in breaths, `0..MASCOT_IDLE_CYCLES`; read only in the draw layer. A new [pose] starts at 0; at
 * [MASCOT_IDLE_CYCLES] every transform is exactly at rest.
 */
@Stable
internal class MascotIdleState {
    val phase = Animatable(MASCOT_IDLE_CYCLES)
    var pose: MascotPose? by mutableStateOf(null)
    var visible: Boolean by mutableStateOf(true)
}

@Composable
private fun rememberMascotIdle(
    pose: MascotPose,
    active: Boolean,
): MascotIdleState {
    val state = remember { MascotIdleState() }
    val playing = active && state.visible
    LaunchedEffect(pose, active, playing) {
        if (pose != state.pose) {
            state.pose = pose
            state.phase.snapTo(if (active) 0f else MASCOT_IDLE_CYCLES)
        }
        when {
            !active -> {
                state.phase.snapTo(MASCOT_IDLE_CYCLES)
            }

            // Off screen: pause where it is; it continues when scrolled back into view.
            playing && state.phase.value < MASCOT_IDLE_CYCLES -> {
                val remaining = ((1f - state.phase.value / MASCOT_IDLE_CYCLES) * MASCOT_IDLE_MILLIS).roundToInt()
                state.phase.animateTo(MASCOT_IDLE_CYCLES, tween(durationMillis = remaining, easing = LinearEasing))
            }
        }
    }
    return state
}
