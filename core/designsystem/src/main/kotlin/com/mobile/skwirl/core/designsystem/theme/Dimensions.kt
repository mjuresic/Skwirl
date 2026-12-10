package com.mobile.skwirl.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** TOKENS.md §6: the 4 dp spacing grid. Names follow the multiple of 4. */
@Immutable
data class SkwirlSpacing(
    val space1: Dp = 4.dp,
    val space2: Dp = 8.dp,
    val space3: Dp = 12.dp,
    val space4: Dp = 16.dp,
    val space6: Dp = 24.dp,
    val space8: Dp = 32.dp,
    val space12: Dp = 48.dp,
)

/**
 * TOKENS.md §1, §4, §6 and VISUAL_DIRECTION.md §5: component sizes and window width breakpoints.
 *
 * v2: the range track is a 4 dp hairline under an 8 dp fill; the hero condition icon is 64 dp.
 */
@Immutable
data class SkwirlSizes(
    val minTouchTarget: Dp = 48.dp,
    val stopTouchTarget: Dp = 64.dp,
    val rowMinHeight: Dp = 56.dp,
    val iconInline: Dp = 20.dp,
    val iconControl: Dp = 24.dp,
    val iconHero: Dp = 64.dp,
    val iconIllustration: Dp = 48.dp,
    val illustration: Dp = 96.dp,
    val contentMaxWidth: Dp = 640.dp,
    val listPaneWidth: Dp = 360.dp,
    val mediumWidthBreakpoint: Dp = 600.dp,
    val expandedWidthBreakpoint: Dp = 840.dp,
    val rangeTrackHeight: Dp = 4.dp,
    val rangeFillHeight: Dp = 8.dp,
    val rangeMinFillWidth: Dp = 8.dp,
    val rangeMinWidth: Dp = 80.dp,
    val rangeMarkerRing: Dp = 16.dp,
    val rangeMarkerCore: Dp = 10.dp,
    val focusRingWidth: Dp = 3.dp,
    val focusRingOffset: Dp = 2.dp,
    val tileMinHeight: Dp = 112.dp,
    val badgeMinHeight: Dp = 32.dp,
    val errorMaxWidth: Dp = 360.dp,
    val sheetEdge: Dp = 1.dp,
    val mascotState: Dp = 136.dp,
    val mascotHero: Dp = 140.dp,
    val mascotHeroWide: Dp = 184.dp,
    val welcomeScene: Dp = 240.dp,
    val welcomeSceneMascot: Dp = 228.dp,
)

/** TOKENS.md §7: tonal elevation levels (Material 3 levels 0–3). */
@Immutable
data class SkwirlElevation(
    val level0: Dp = 0.dp,
    val level1: Dp = 1.dp,
    val level2: Dp = 3.dp,
    val level3: Dp = 6.dp,
)

private const val LARGE_FONT_SCALE = 1.5f

/** TOKENS.md §9 `largeFont`: layouts reflow (stack, one column, list view) from this font scale up. */
@Composable
@ReadOnlyComposable
fun isLargeFont(): Boolean = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
