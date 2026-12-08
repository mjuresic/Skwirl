// Layout measures of city search from docs/design/SCREENS.md §2 and VISUAL_DIRECTION.md §3.3: the dp values are the
// definition, not magic numbers (narrow scope, ADR-0005). Shared tokens come from SkwirlTheme.
@file:Suppress("MagicNumber")

package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.ui.unit.dp

/** Search-only measures. Anything reused by other screens belongs in `SkwirlTheme.sizes` instead. */
internal object SearchDimens {
    /** The field: a 56 dp pill, its focused edge 2 dp (TOKENS.md §1 focus is a 3 dp ring for controls; text fields use
     * the Material 2 dp indicator). */
    val FieldHeight = 56.dp
    val FieldFocusedEdge = 2.dp

    /** Leading circle of a place row and the gap between its two lines. */
    val RowIconCircle = 40.dp
    val RowLineGap = 2.dp

    /** How far the sheet rises when search opens (MOTION: sheet coming in, `motionEnter`). */
    val SheetRise = 32.dp
}
