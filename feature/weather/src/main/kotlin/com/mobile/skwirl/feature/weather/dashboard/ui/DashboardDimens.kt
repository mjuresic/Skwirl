// Layout measures of the Weather home from docs/design/VISUAL_DIRECTION.md §4 and §6: the dp values are the
// definition, not magic numbers (narrow scope, ADR-0005). Shared tokens come from SkwirlTheme.
@file:Suppress("MagicNumber")

package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.unit.dp

/** Dashboard-only measures. Anything reused by other screens belongs in `SkwirlTheme.sizes` instead. */
internal object DashboardDimens {
    /** The atmosphere continues this far under the sheet's top edge, so its rounded corners show against tint. */
    val AtmosphereUnderSheet = 48.dp

    val TopBar = 64.dp

    /** Inner start padding and corner of the place selector's pill (SCREENS.md §1.3). */
    val SelectorPadding = 8.dp
    val SelectorCorner = 24.dp
    val RefreshLine = 2.dp

    /** The invisible live-region node that announces the load; drawn nowhere, big enough to be kept in the tree. */
    val StatusNode = 1.dp
    val SheetCorner = 28.dp

    /** Space between the provenance line and the sheet. */
    val HeroBottom = 32.dp

    // How far the hero mascot's feet overlap the sheet's top edge.
    val MascotFooting = 6.dp
    val SheetTopPadding = 24.dp
    val SectionGap = 32.dp
    val HeaderGap = 12.dp
    val MediumHeroGap = 24.dp
    val ExpandedColumnGap = 24.dp
    val ExpandedColumnMin = 360.dp
    val ExpandedSheetMaxWidth = 1040.dp

    // Hourly curve strip (§6.1).
    val HourColumnMin = 56.dp
    val HourColumnPadding = 8.dp
    val HourIconGap = 8.dp
    val CurveBand = 52.dp
    val CurveBandInset = 8.dp
    val CurveStroke = 2.5.dp
    val PrecipGap = 4.dp
    val PrecipBand = 36.dp
    val PrecipBarWidth = 14.dp
    val PrecipBarRadius = 4.dp
    val PrecipBarMin = 3.dp
    val PrecipLabelGap = 4.dp
    val GridLine = 1.dp
    val HourFocusRadius = 12.dp
    val StripContentPadding = 16.dp
    val StripEntranceOffset = 24.dp

    // Daily rows (§6.2).
    val DayLabelMin = 64.dp
    val DayLabelMinTight = 56.dp
    val DayGap = 12.dp
    val DayGapTight = 8.dp
    val DayPrecip = 52.dp
    val DayTemperature = 36.dp
    val DayTemperatureTwoLine = 48.dp
    val DropletInline = 16.dp

    // Motion distances (MOTION.md §2, §3).
    val RiseOffset = 12.dp
    val TemperatureSlide = 16.dp

    // Pull-to-refresh acorn (MOTION.md §5).
    val IndicatorSize = 40.dp
    val IndicatorTravel = 56.dp

    // Loading skeleton (§4.1).
    val SkeletonHourWidth = 40.dp
    val SkeletonHourHeight = 132.dp
    val SkeletonLine = 16.dp
    val SkeletonTitle = 20.dp
    val SkeletonTitleWidth = 140.dp
}

/** `fontScale` from which day rows take two lines (W-021 critique: MUST). Hourly list and hero use `isLargeFont()`. */
internal const val TWO_LINE_DAY_FONT_SCALE = 1.3f

/** The y-scale of the hourly curve is never narrower than this many degrees (§6.1). */
internal const val MIN_CURVE_SPAN_CELSIUS = 4.0

/** Alpha at the top of the decorative curve fill; the only alpha on the screen (§6.1). */
internal const val CURVE_FILL_ALPHA = 0.20f

/** Floor of the hero numeral's auto-size, in sp (TOKENS.md §9). */
internal const val HERO_NUMERAL_MIN_SP = 44

/** Stagger of the entrance groups and of the range-bar rows, in ms (MOTION.md §2, §7). */
internal const val ENTRANCE_STAGGER_MILLIS = 50
internal const val RANGE_ROW_STAGGER_MILLIS = 40

/** `motionEnter` easing (TOKENS.md §8), for progress values the dashboard derives itself. */
internal val EnterEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** The acorn starts tilted by this many degrees and is upright at the refresh threshold (MOTION.md §5). */
internal const val ACORN_TILT = -25f

/** How far past the threshold the acorn follows the finger, as a fraction of the threshold. */
internal const val MAX_PULL = 1.5f
