// Motion tokens from docs/design/TOKENS.md §8: the Bézier control points are the definition, not magic numbers
// (narrow scope, ADR-0005).
@file:Suppress("MagicNumber")

package com.mobile.skwirl.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable

private val StandardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val EnterEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val ExitEasing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/**
 * TOKENS.md §8. When [reduced] is true every duration is 0 and every spec snaps; callers must also drop slides,
 * scales, shimmer and decorative animation, and scroll immediately.
 */
@Immutable
data class SkwirlMotion(
    val reduced: Boolean = false,
) {
    val fastMillis: Int get() = duration(FAST)
    val standardMillis: Int get() = duration(STANDARD)
    val enterMillis: Int get() = duration(ENTER)
    val exitMillis: Int get() = duration(EXIT)
    val settleMillis: Int get() = duration(SETTLE)

    /** Press, toggle, icon swap. */
    fun <T> fast(): FiniteAnimationSpec<T> = spec(fastMillis, StandardEasing)

    /** Strip and list swap, banner enter and exit, content crossfade. */
    fun <T> standard(): FiniteAnimationSpec<T> = spec(standardMillis, StandardEasing)

    /** Sheet, search or pane coming in. */
    fun <T> enter(): FiniteAnimationSpec<T> = spec(enterMillis, EnterEasing)

    /** Sheet, search or pane going out. */
    fun <T> exit(): FiniteAnimationSpec<T> = spec(exitMillis, ExitEasing)

    /**
     * Hero atmosphere glow settle (MOTION.md lead decision): linear, runs once per arrival, then static. Finite and under
     * 5 s (WCAG 2.2.2).
     */
    fun <T> settle(): FiniteAnimationSpec<T> = spec(settleMillis, LinearEasing)

    private fun duration(millis: Int) = if (reduced) 0 else millis

    private fun <T> spec(
        millis: Int,
        easing: Easing,
    ): FiniteAnimationSpec<T> = if (reduced) snap() else tween(durationMillis = millis, easing = easing)

    private companion object {
        const val FAST = 100
        const val STANDARD = 200
        const val ENTER = 300
        const val EXIT = 200
        const val SETTLE = 4000
    }
}
