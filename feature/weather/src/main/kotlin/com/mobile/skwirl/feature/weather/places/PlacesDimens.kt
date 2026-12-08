package com.mobile.skwirl.feature.weather.places

import androidx.compose.ui.unit.dp

/** Saved places sizes that are not design tokens (TOKENS.md has the shared ones). */
internal object PlacesDimens {
    /** Gap between a row's text lines, as in search rows. */
    val LineGap = 2.dp

    /** The clock beside "Retrieved {age}", sized to `bodyMedium`. */
    val StaleIcon = 16.dp

    /** The search entry: the same 56 dp pill as the search field it opens. */
    val SearchEntryHeight = 56.dp

    /** Space kept below the rows while a snackbar shows: its height plus its margin. */
    val SnackbarClearance = 80.dp

    /** Placeholder line heights of the loading skeleton. */
    val SkeletonTitle = 16.dp
    val SkeletonLine = 12.dp
    val SkeletonTitleWidth = 120.dp
    val SkeletonLineWidth = 200.dp
}
