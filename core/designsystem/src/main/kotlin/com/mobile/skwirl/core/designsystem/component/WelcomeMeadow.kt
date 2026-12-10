package com.mobile.skwirl.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.layout.onVisibilityChanged
import com.mobile.skwirl.core.designsystem.theme.Atmosphere
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import kotlin.math.PI
import kotlin.math.sin

/** Length of the welcome meadow's one-time motion. Under 5 s, so it needs no pause control (WCAG 2.2.2). */
const val WELCOME_MEADOW_MILLIS = 3_200
internal const val WELCOME_MEADOW_SECONDS = WELCOME_MEADOW_MILLIS / 1_000f

/**
 * V-002: the waving mascot standing on a little meadow under a clear sky. By day it has rolling hills, an oak, acorns,
 * the sun and clouds. In dark theme it shows a moon and stars. Shown on the welcome screen when there is room (see
 * `hasSkwirlMascotRoom`).
 *
 * Motion plays once per saved state: the clouds drift into place, the sun glows (or the stars twinkle), and an acorn
 * drops beside the mascot with a small bounce. The mascot plays its own entrance ([mascotProgress]) and idle. All of it
 * runs in the draw phase. It ends early, at rest, when the scene leaves the screen. Under reduced motion it is
 * never played. Decorative: no semantics, so the caller says in words what matters.
 */
@Composable
fun WelcomeMeadow(
    mascotProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    var visible by remember { mutableStateOf(true) }
    val time = rememberWelcomeMeadowTime(play = visible && !SkwirlTheme.motion.reduced)
    WelcomeMeadowFrame(
        timeSeconds = { time.value },
        mascotProgress = mascotProgress,
        modifier = modifier.onVisibilityChanged(minFractionVisible = 0f) { visible = it },
    )
}

/**
 * Meadow time in seconds: `0 → WELCOME_MEADOW_SECONDS` once while [play] holds, otherwise at rest at the end. If [play]
 * turns false part-way, it ends. The played flag is saved, so rotation or recreation does not replay it.
 */
@Composable
internal fun rememberWelcomeMeadowTime(play: Boolean): State<Float> {
    val time = remember { Animatable(WELCOME_MEADOW_SECONDS) }
    var played by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(play) {
        if (!play) {
            time.snapTo(WELCOME_MEADOW_SECONDS)
        } else if (!played) {
            played = true
            time.snapTo(0f)
            time.animateTo(WELCOME_MEADOW_SECONDS, tween(WELCOME_MEADOW_MILLIS, easing = LinearEasing))
        }
    }
    return time.asState()
}

/**
 * The meadow at [timeSeconds]. Deterministic, so previews and screenshot fixtures can freeze it; the app uses
 * [WelcomeMeadow]. At [WELCOME_MEADOW_SECONDS] (and beyond) everything is at rest.
 */
@Composable
fun WelcomeMeadowFrame(
    timeSeconds: () -> Float,
    mascotProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val colors = SkwirlTheme.colors
    val paint = MeadowPaint(colors.illustration, colors.atmospheres[Atmosphere.CLEAR, colors.illustration.daypart])
    val sizes = SkwirlTheme.sizes
    Box(modifier.fillMaxWidth().height(sizes.welcomeScene).clip(SkwirlTheme.shapes.extraLarge)) {
        Spacer(
            Modifier.matchParentSize().drawWithCache {
                val shapes = MeadowShapes(size, density)
                onDrawBehind { drawMeadow(paint, shapes, timeSeconds()) }
            },
        )
        SkwirlMascot(
            pose = MascotPose.WELCOME,
            height = sizes.welcomeSceneMascot,
            progress = mascotProgress,
            // Feet just into the near hill's crest (see MeadowShapes.HILL_CREST).
            modifier = Modifier.align(Alignment.BottomCenter).offset(y = -(sizes.welcomeScene * MASCOT_LIFT)),
        )
    }
}

/** Mascot canvas bottom above the scene bottom, as a fraction of the scene height (the crest minus a little sink). */
private const val MASCOT_LIFT = 0.235f

/** 0 → 1 → 0 over the scene: the sun's glow swell. */
internal fun meadowPulse(t: Float): Float = sin(PI.toFloat() * (t / WELCOME_MEADOW_SECONDS).coerceIn(0f, 1f))

/** 1 → 0, easing out: how far the clouds still have to drift to their resting place. */
internal fun meadowDrift(t: Float): Float {
    val remaining = 1f - (t / WELCOME_MEADOW_SECONDS).coerceIn(0f, 1f)
    return remaining * remaining * remaining
}

/**
 * Height of the falling acorn above where it lands, as a fraction of [fall] (the height it drops from) or of a small
 * bounce. Waits off scene, falls with gravity, bounces once, then rests at 0.
 */
internal fun meadowAcornHeight(
    t: Float,
    fall: Float,
    bounce: Float,
): Float =
    when {
        t < ACORN_DROP_AT -> {
            fall
        }

        t < ACORN_LAND_AT -> {
            val p = (t - ACORN_DROP_AT) / (ACORN_LAND_AT - ACORN_DROP_AT)
            fall * (1f - p * p)
        }

        t < ACORN_REST_AT -> {
            bounce * sin(PI.toFloat() * (t - ACORN_LAND_AT) / (ACORN_REST_AT - ACORN_LAND_AT))
        }

        else -> {
            0f
        }
    }

/** Degrees the acorn has spun: it tumbles while falling and settles upright. */
internal fun meadowAcornSpin(t: Float): Float =
    when {
        t < ACORN_DROP_AT -> ACORN_SPIN_DEGREES
        t < ACORN_REST_AT -> ACORN_SPIN_DEGREES * (1f - (t - ACORN_DROP_AT) / (ACORN_REST_AT - ACORN_DROP_AT))
        else -> 0f
    }

internal const val ACORN_DROP_AT = 0.7f
internal const val ACORN_LAND_AT = 1.35f
internal const val ACORN_REST_AT = 1.7f
private const val ACORN_SPIN_DEGREES = 540f
