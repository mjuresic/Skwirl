package com.mobile.skwirl.feature.weather

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId

/** Set once by the app before composition; true only in benchmark builds (BuildConfig.BENCHMARK_SELECTORS). */
object BenchmarkSelectors {
    @Volatile
    var enabled: Boolean = false
}

/** Benchmark-build-only resource ids for UI Automator; otherwise keeps [fallbackTag] (a plain test tag) or nothing. */
@OptIn(ExperimentalComposeUiApi::class)
internal fun Modifier.benchmarkSelectorTag(
    tag: String,
    fallbackTag: String? = null,
): Modifier =
    if (BenchmarkSelectors.enabled) {
        // Dialogs and popups have their own semantics roots.
        testTag(tag).semantics { testTagsAsResourceId = true }
    } else if (fallbackTag != null) {
        testTag(fallbackTag)
    } else {
        this
    }
