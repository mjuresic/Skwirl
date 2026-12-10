package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.TransformOrigin
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.dashboard.MascotChatter
import com.mobile.skwirl.feature.weather.dashboard.PARTY_AT_TAP
import kotlin.math.PI
import kotlin.math.sin

/**
 * V-003 motion for the tapped mascot, read only in the draw layer: [squash] is 0 → 1 → 0 once per tap reply, and
 * [spin] runs 0 → 1 once when the act starts (a hop and one turn about the vertical axis, so the mascot faces the
 * viewer again at the end). Both stay at rest under reduced motion.
 */
@Stable
internal class MascotAntics {
    internal val squashTime = Animatable(1f)
    internal val spinTime = Animatable(0f)

    fun squash(): Float = sin(PI.toFloat() * squashTime.value)

    fun spin(): Float = spinTime.value
}

@Composable
internal fun rememberMascotAntics(chatter: MascotChatter): MascotAntics {
    val antics = remember { MascotAntics() }
    val reduced = SkwirlTheme.motion.reduced
    LaunchedEffect(chatter.taps, reduced) {
        if (reduced) return@LaunchedEffect
        if (chatter.taps in 1 until PARTY_AT_TAP) {
            antics.squashTime.snapTo(0f)
            antics.squashTime.animateTo(1f, tween(SQUASH_MILLIS, easing = LinearEasing))
        } else if (chatter.partying && chatter.step == 0) {
            antics.spinTime.snapTo(0f)
            antics.spinTime.animateTo(1f, tween(SPIN_MILLIS, easing = FastOutSlowInEasing))
            antics.spinTime.snapTo(0f)
        }
    }
    return antics
}

/** Transforms pivot on the feet, so the mascot squashes and spins where it stands. */
internal val MascotFeet = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)
internal const val SQUASH_WIDEN = 0.06f
internal const val SQUASH_FLATTEN = 0.08f
internal const val FULL_TURN = 360f
private const val SQUASH_MILLIS = 280
private const val SPIN_MILLIS = 900
