package com.mobile.skwirl.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import com.mobile.skwirl.core.designsystem.R
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Horizontal positions in pixels, left to right. Null parts are not drawn. */
internal data class RangeBarGeometry(
    val fill: ClosedFloatingPointRange<Float>?,
    val markerCenter: Float?,
)

/**
 * Places a day's [low]..[high] and the [current] marker on the shared week scale. A short or empty range keeps
 * [minFillWidth]; a scale with no span centres everything; the marker stays fully inside the bar.
 */
@Suppress("LongParameterList") // Pure geometry: six plain numbers are clearer than a one-use holder type.
internal fun rangeBarGeometry(
    low: Float?,
    high: Float?,
    current: Float?,
    scale: ClosedFloatingPointRange<Float>,
    width: Float,
    minFillWidth: Float,
    markerRadius: Float,
): RangeBarGeometry {
    val span = scale.endInclusive - scale.start

    fun position(value: Float) = if (span <= 0f) width / 2 else ((value - scale.start) / span).coerceIn(0f, 1f) * width

    val fill =
        if (low == null || high == null) {
            null
        } else {
            var start = position(min(low, high))
            var end = position(max(low, high))
            val minimum = min(minFillWidth, width)
            if (end - start < minimum) {
                start = ((start + end - minimum) / 2).coerceIn(0f, width - minimum)
                end = start + minimum
            }
            start..end
        }
    val radius = min(markerRadius, width / 2)
    return RangeBarGeometry(fill, current?.let { position(it).coerceIn(radius, width - radius) })
}

/** Text equivalent of the bar, rounded to whole degrees Celsius, naming anything that is missing. */
@Composable
fun temperatureRangeDescription(
    low: Float?,
    high: Float?,
    current: Float? = null,
): String {
    val lowValue = low?.roundToInt()
    val highValue = high?.roundToInt()
    val lowText =
        when {
            lowValue == null -> stringResource(R.string.ds_range_low_missing)
            highValue == null -> pluralStringResource(R.plurals.ds_range_low_with_unit, abs(lowValue), lowValue)
            else -> stringResource(R.string.ds_range_low, lowValue)
        }
    val highText =
        if (highValue == null) {
            stringResource(R.string.ds_range_high_missing)
        } else {
            pluralStringResource(R.plurals.ds_range_high, abs(highValue), highValue)
        }
    val range = stringResource(R.string.ds_range_description, lowText, highText)
    val currentValue = current?.roundToInt() ?: return range
    val current = pluralStringResource(R.plurals.ds_range_current, abs(currentValue), currentValue)
    return stringResource(R.string.ds_range_with_current, range, current)
}

/**
 * The fill drawn at reveal [progress] (MOTION.md §7): it grows from the low end towards the high end. Null when nothing
 * is visible yet.
 */
internal fun revealedFill(
    fill: ClosedFloatingPointRange<Float>,
    progress: Float,
): ClosedFloatingPointRange<Float>? {
    val p = progress.coerceIn(0f, 1f)
    if (p == 0f) return null
    return fill.start..(fill.start + (fill.endInclusive - fill.start) * p)
}

/** Today's marker scales in over the last `motionFast` of the `motionEnter` reveal (MOTION.md §7). */
internal fun revealedMarkerScale(progress: Float): Float =
    ((progress.coerceIn(0f, 1f) - MARKER_REVEAL_START) / (1f - MARKER_REVEAL_START)).coerceIn(0f, 1f)

private const val MARKER_REVEAL_START = 2f / 3f

/**
 * A day's temperature range on the week's shared scale, with an optional current-temperature marker (TOKENS.md §4,
 * VISUAL_DIRECTION.md §5): an 8 dp acorn pill sitting on a 4 dp hairline track. Place it only on `surface`,
 * `surfaceContainerLow` or `sheet`, never on the atmosphere. 80 dp wide unless the caller gives it more, e.g. the
 * remaining width of a row.
 *
 * @param low null (or [high] null) shows a visible "—" instead of the bar and no marker (SCREENS.md, 7 days).
 * @param scaleMin lowest of all lows, highs and the current temperature shown together.
 * @param scaleMax highest of the same values.
 * @param contentDescription text equivalent. Pass null when the surrounding merged row already says the same values;
 *   the bar then has no semantics at all.
 * @param revealProgress entry reveal from 0 to 1, read only while drawing so animating it never recomposes. The track
 *   and the semantics are complete from the first frame; pass a constant `{ 1f }` (the default) under reduced motion.
 */
@Composable
fun TemperatureRangeBar(
    low: Float?,
    high: Float?,
    scaleMin: Float,
    scaleMax: Float,
    modifier: Modifier = Modifier,
    current: Float? = null,
    contentDescription: String? = temperatureRangeDescription(low, high, current),
    revealProgress: () -> Float = { 1f },
) {
    val colors = SkwirlTheme.colors
    val sizes = SkwirlTheme.sizes
    if (low == null || high == null) {
        MissingRangePlaceholder(contentDescription, modifier)
        return
    }
    Canvas(
        modifier =
            modifier
                // A preferred size: a caller's weight() or fillMaxWidth() wins, otherwise the bar is its minimum width.
                .size(width = sizes.rangeMinWidth, height = sizes.rangeMarkerRing)
                .clearAndSetSemantics {
                    if (contentDescription != null) this.contentDescription = contentDescription
                },
    ) {
        val geometry =
            rangeBarGeometry(
                low = low,
                high = high,
                current = current,
                scale = scaleMin..scaleMax,
                width = size.width,
                minFillWidth = sizes.rangeMinFillWidth.toPx(),
                markerRadius = sizes.rangeMarkerRing.toPx() / 2,
            )
        val progress = revealProgress()
        drawPill(colors.rangeTrack, 0f..size.width, sizes.rangeTrackHeight.toPx())
        geometry.fill
            ?.let { revealedFill(it, progress) }
            ?.let { drawPill(colors.rangeFill, it, sizes.rangeFillHeight.toPx()) }
        val markerScale = revealedMarkerScale(progress)
        if (markerScale > 0f) {
            geometry.markerCenter?.let { x ->
                val center = Offset(mirrored(x), size.height / 2)
                drawCircle(colors.rangeMarkerRing, radius = markerScale * sizes.rangeMarkerRing.toPx() / 2, center = center)
                drawCircle(colors.rangeMarkerCore, radius = markerScale * sizes.rangeMarkerCore.toPx() / 2, center = center)
            }
        }
    }
}

/** Visible "—" in place of a bar whose range is incomplete; spoken text stays the full description (or none). */
@Composable
private fun MissingRangePlaceholder(
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val sizes = SkwirlTheme.sizes
    Box(
        // Minimums, not a fixed size: the dash grows with the font instead of being clipped at 200 %.
        modifier = modifier.widthIn(min = sizes.rangeMinWidth).heightIn(min = sizes.rangeMarkerRing),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = MISSING_RANGE_PLACEHOLDER,
            // The same style as the "—" of the missing low and high beside it.
            style = SkwirlTheme.typography.bodyLarge,
            color = SkwirlTheme.colorScheme.onSurfaceVariant,
            modifier =
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier.clearAndSetSemantics {}
                },
        )
    }
}

internal const val MISSING_RANGE_PLACEHOLDER = "\u2014"

private fun DrawScope.mirrored(x: Float) = if (layoutDirection == LayoutDirection.Rtl) size.width - x else x

private fun DrawScope.drawPill(
    color: Color,
    span: ClosedFloatingPointRange<Float>,
    height: Float,
) {
    val left = min(mirrored(span.start), mirrored(span.endInclusive))
    drawRoundRect(
        color = color,
        topLeft = Offset(left, (size.height - height) / 2),
        size = Size(span.endInclusive - span.start, height),
        cornerRadius = CornerRadius(height / 2),
    )
}
