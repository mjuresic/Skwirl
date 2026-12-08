// Pure layout and motion rules of the Weather home, unit-tested in DashboardLogicTest.

package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

/** Window width classes of TOKENS.md §6, decided on the whole app window width (not the width left beside the rail). */
internal enum class WidthClass { COMPACT, MEDIUM, EXPANDED }

internal fun widthClass(
    width: Dp,
    medium: Dp,
    expanded: Dp,
): WidthClass =
    when {
        width >= expanded -> WidthClass.EXPANDED
        width >= medium -> WidthClass.MEDIUM
        else -> WidthClass.COMPACT
    }

/** Gaps in a one-line day row: day | icon | chance | low | bar | high. */
private const val GAPS_PER_ROW = 5

/** How a day row is laid out at the available width and font scale (VISUAL_DIRECTION.md §6.2, W-021 critique). */
internal enum class DayRowLayout { REGULAR, TIGHT, TWO_LINE }

/**
 * One line with the regular 64 dp day column and 12 dp gaps when the bar keeps at least 80 dp; otherwise the same
 * line with a 56 dp day column and 8 dp gaps (a 360 dp phone); otherwise, and always from `fontScale` 1.3, two lines.
 */
internal fun dayRowLayout(
    rowWidth: Dp,
    fontScale: Float,
    minBarWidth: Dp,
    iconWidth: Dp,
): DayRowLayout {
    if (fontScale >= TWO_LINE_DAY_FONT_SCALE) return DayRowLayout.TWO_LINE

    fun barWidth(
        day: Dp,
        gap: Dp,
    ) = rowWidth - day - iconWidth - DashboardDimens.DayPrecip - DashboardDimens.DayTemperature * 2 - gap * GAPS_PER_ROW
    return when {
        barWidth(DashboardDimens.DayLabelMin, DashboardDimens.DayGap) >= minBarWidth -> DayRowLayout.REGULAR
        barWidth(DashboardDimens.DayLabelMinTight, DashboardDimens.DayGapTight) >= minBarWidth -> DayRowLayout.TIGHT
        else -> DayRowLayout.TWO_LINE
    }
}

/** Progress of row [index] at [elapsedMillis] into the staggered reveal (MOTION.md §7): 300 ms each, 40 ms apart. */
internal fun rowRevealProgress(
    index: Int,
    elapsedMillis: Float,
    enterMillis: Int,
): Float {
    if (enterMillis <= 0) return 1f
    return ((elapsedMillis - index * RANGE_ROW_STAGGER_MILLIS) / enterMillis).coerceIn(0f, 1f)
}

/**
 * The sheet's top outline: up the start corner arc, along the top, down the end corner arc, inset by [inset] so the
 * stroke stays inside the sheet.
 */
internal fun sheetEdgePath(
    width: Float,
    corner: Float,
    inset: Float,
): Path =
    Path().apply {
        val r = corner - inset
        moveTo(inset, corner)
        arcTo(Rect(inset, inset, inset + 2 * r, inset + 2 * r), START_ARC_DEGREES, QUARTER_TURN_DEGREES, false)
        lineTo(width - corner, inset)
        arcTo(Rect(width - inset - 2 * r, inset, width - inset, inset + 2 * r), TOP_DEGREES, QUARTER_TURN_DEGREES, false)
    }

private const val START_ARC_DEGREES = 180f
private const val TOP_DEGREES = 270f
private const val QUARTER_TURN_DEGREES = 90f

/** The window width class (TOKENS.md §6), measured on the whole window, not the width left beside the rail. */
@Composable
internal fun currentWindowWidthClass(): WidthClass {
    val sizes = SkwirlTheme.sizes
    val window = LocalWindowInfo.current.containerSize
    val width = with(LocalDensity.current) { window.width.toDp() }
    return widthClass(width, sizes.mediumWidthBreakpoint, sizes.expandedWidthBreakpoint)
}
