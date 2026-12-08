package com.mobile.skwirl.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.unit.LayoutDirection
import com.mobile.skwirl.core.designsystem.theme.Atmosphere
import com.mobile.skwirl.core.designsystem.theme.AtmosphereColors
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlMotion
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import kotlin.math.roundToInt

// VISUAL_DIRECTION.md §3.2 geometry and MOTION.md lead decision (glow settle).
private const val MID_STOP = 0.55f
private const val GLOW_REST_X = 0.85f
private const val GLOW_START_X = 0.92f
private const val GLOW_RADIUS = 0.7f

/**
 * Horizontal glow centre for a settle [progress] from 0 (arrival) to 1 (rest): 0.92 w → 0.85 w from the start edge,
 * mirrored in RTL so the glow always sits in the top end corner.
 */
internal fun glowCenterX(
    width: Float,
    progress: Float,
    layoutDirection: LayoutDirection,
): Float {
    val fraction = GLOW_START_X + (GLOW_REST_X - GLOW_START_X) * progress.coerceIn(0f, 1f)
    return if (layoutDirection == LayoutDirection.Rtl) width * (1f - fraction) else width * fraction
}

/**
 * Animation state of one [AtmosphereBackground]: the palette being faded out, the crossfade towards [current], and the
 * one-off glow settle. Values are read only in the draw phase, so animating them never recomposes.
 */
@Stable
internal class AtmosphereMotionState(
    initial: AtmosphereColors,
) {
    var current: AtmosphereColors by mutableStateOf(initial)
        private set
    var previous: AtmosphereColors? by mutableStateOf(null)
        private set
    val crossfade = Animatable(1f)
    val settle = Animatable(0f)
    private var arrival: Any? = NoArrival
    private var palette: Any? = NoPalette

    /**
     * Fades from what is shown now to [target] over `motionStandard`. Under reduced motion it jumps straight to [target]
     * and also finishes a fade that was interrupted when reduced motion was switched on.
     */
    suspend fun crossfadeTo(
        target: AtmosphereColors,
        motion: SkwirlMotion,
    ) {
        if (motion.reduced) {
            show(target)
            crossfade.snapTo(1f)
            return
        }
        if (target == current) return
        previous = current
        current = target
        crossfade.snapTo(0f)
        crossfade.animateTo(1f, motion.standard())
        previous = null
    }

    /**
     * Shows [target] at once when the theme palette changed (light ↔ dark), because the hero text flips its colour in the
     * same frame and must never sit over the other theme's sky. Weather and daypart changes within a palette crossfade.
     */
    fun syncPalette(
        paletteKey: Any?,
        target: AtmosphereColors,
    ) {
        if (paletteKey == palette) return
        if (palette !== NoPalette) show(target)
        palette = paletteKey
    }

    // Drawing ignores the crossfade progress while nothing is being faded out.
    private fun show(target: AtmosphereColors) {
        previous = null
        current = target
    }

    /**
     * Runs or continues the glow settle of [arrivalKey] over `motionSettle`. A new arrival (e.g. another place, even with
     * the same sky) starts the settle again; cancelling it for the same arrival (out of view, app in the background)
     * pauses it where it is. Reduced motion jumps to rest.
     */
    suspend fun runSettle(
        arrivalKey: Any?,
        motion: SkwirlMotion,
    ) {
        noteArrival(arrivalKey)
        if (motion.reduced) {
            settle.snapTo(1f)
            return
        }
        val remaining = ((1f - settle.value) * motion.settleMillis).roundToInt()
        if (remaining > 0) settle.animateTo(1f, tween(durationMillis = remaining, easing = LinearEasing))
    }

    /**
     * Records [arrivalKey] whether or not a glow is visible, so an arrival without a glow (cloudy, off screen) still counts:
     * returning to an earlier place afterwards settles its glow again.
     */
    suspend fun noteArrival(arrivalKey: Any?) {
        if (arrivalKey != arrival) {
            arrival = arrivalKey
            settle.snapTo(0f)
        }
    }

    private object NoPalette

    private object NoArrival
}

/**
 * The hero atmosphere (VISUAL_DIRECTION.md §3.2): a condition × day/night vertical gradient that fades into `background`,
 * with a soft radial glow in the top end corner for clear skies and partly cloudy days.
 *
 * Purely decorative (no semantics). Only `SkwirlTheme.colors.heroOn`, `heroOnVariant` and `heroAccent` (and solid status
 * banners) may be placed in [content]: those are the only colours verified against every sampled colour of the gradient.
 * The box is as tall as [content] (plus the caller's modifier), so it grows with the hero at large font sizes.
 *
 * Motion: a change of [atmosphere] or [daypart] crossfades (`motionStandard`); a light/dark theme switch changes the sky
 * at once, together with the hero text. Where a glow exists it settles once per [arrivalKey] (e.g. the place id): it
 * drifts from 0.92 w to 0.85 w and fades in over `motionSettle`, then holds still.
 * The settle pauses while the box is out of view or the app is in the background, and both motions are instant under
 * reduced motion.
 *
 * @param arrivalKey a new value starts a new arrival and so a new glow settle; the default settles once per composition.
 */
@Composable
fun AtmosphereBackground(
    atmosphere: Atmosphere,
    daypart: Daypart,
    modifier: Modifier = Modifier,
    arrivalKey: Any? = Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = SkwirlTheme.colors.atmospheres
    val colors = palette[atmosphere, daypart]
    val state = remember { AtmosphereMotionState(colors) }
    AtmosphereBackground(colors, state, modifier, arrivalKey, paletteKey = palette, content = content)
}

@Composable
internal fun AtmosphereBackground(
    colors: AtmosphereColors,
    state: AtmosphereMotionState,
    modifier: Modifier = Modifier,
    arrivalKey: Any? = Unit,
    paletteKey: Any? = Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val motion = SkwirlTheme.motion
    // Runs when the composition is applied, before this frame is drawn, so a theme switch never shows a crossfade.
    SideEffect { state.syncPalette(paletteKey, colors) }
    var visible by remember { mutableStateOf(true) }
    // Launched before the settle so that a new arrival sees which palette is being faded out.
    LaunchedEffect(colors, motion.reduced) { state.crossfadeTo(colors, motion) }
    // The settle waits for a glow: a loading or unknown sky first does not use up the arrival.
    val hasGlow = colors.glow != null
    // Every arrival is recorded, even without a glow or while off screen; only playback waits for a visible glow.
    LaunchedEffect(arrivalKey) { state.noteArrival(arrivalKey) }
    LaunchedEffect(arrivalKey, hasGlow, visible, motion.reduced) {
        if (hasGlow && visible) state.runSettle(arrivalKey, motion)
    }
    Box(
        modifier =
            modifier
                .onVisibilityChanged(minFractionVisible = 0f) { visible = it }
                .drawWithCache { drawAtmosphere(state) },
        content = content,
    )
}

private fun CacheDrawScope.drawAtmosphere(state: AtmosphereMotionState): DrawResult {
    val previous = state.previous?.let { atmosphereBrushes(it) }
    val current = atmosphereBrushes(state.current)
    return onDrawBehind {
        val settle = state.settle.value
        previous?.let { drawAtmosphereLayer(it, alpha = 1f, settle = settle) }
        drawAtmosphereLayer(current, alpha = if (previous == null) 1f else state.crossfade.value, settle = settle)
    }
}

private class AtmosphereBrushes(
    val sky: Brush,
    val glow: Brush?,
)

private fun CacheDrawScope.atmosphereBrushes(colors: AtmosphereColors) =
    AtmosphereBrushes(
        sky = Brush.verticalGradient(0f to colors.top, MID_STOP to colors.mid, 1f to colors.bottom),
        // Never Color.Transparent as the end stop: Android interpolates unpremultiplied, so transparent black would
        // darken the halo outside the verified colours. Centred on the origin and translated when drawn, so the
        // settle allocates nothing per frame.
        glow =
            colors.glow?.let { glow ->
                Brush.radialGradient(listOf(glow, glow.copy(alpha = 0f)), center = Offset.Zero, radius = size.width * GLOW_RADIUS)
            },
    )

private fun DrawScope.drawAtmosphereLayer(
    brushes: AtmosphereBrushes,
    alpha: Float,
    settle: Float,
) {
    drawRect(brushes.sky, alpha = alpha)
    val glow = brushes.glow ?: return
    val glowAlpha = alpha * settle
    if (glowAlpha <= 0f) return
    val centerX = glowCenterX(size.width, settle, layoutDirection)
    translate(left = centerX) {
        drawRect(glow, topLeft = Offset(-centerX, 0f), size = size, alpha = glowAlpha)
    }
}
