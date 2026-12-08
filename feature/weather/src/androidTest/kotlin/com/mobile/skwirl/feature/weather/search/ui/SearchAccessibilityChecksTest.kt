package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.location.CurrentLocationControls
import com.mobile.skwirl.feature.weather.location.CurrentLocationState
import com.mobile.skwirl.feature.weather.search.PlaceSearchUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Accessibility Test Framework checks (touch targets, labels, contrast) on every search state, API 34+ device or
 * emulator, strict like `DashboardAccessibilityChecksTest`: warnings fail too. Not a substitute for a TalkBack walkthrough.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 34)
class SearchAccessibilityChecksTest {
    @get:Rule
    val rule = createComposeRule()

    private fun check(
        state: PlaceSearchUiState,
        darkTheme: Boolean = false,
        location: CurrentLocationState? = null,
    ) {
        rule.enableAccessibilityChecks(
            AccessibilityValidator()
                .setRunChecksFromRootView(true)
                .setThrowExceptionFor(AccessibilityCheckResultType.WARNING),
        )
        rule.setContent {
            SkwirlTheme(darkTheme = darkTheme, reduceMotion = true) {
                PlaceSearch(
                    state = state,
                    query = rememberTextFieldState(state.query),
                    actions = PlaceSearchActions(onBack = {}, onSelect = {}, onRetry = {}, onClearRecents = {}),
                    focusField = false,
                    location = location?.let { CurrentLocationControls(it, {}, {}, {}, {}, {}) },
                )
            }
        }
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun idlePasses() = check(SearchSamples.idle)

    @Test
    fun recentPassesInDarkTheme() = check(SearchSamples.recent, darkTheme = true)

    @Test
    fun resultsPassInLightTheme() = check(SearchSamples.results)

    @Test
    fun resultsPassInDarkTheme() = check(SearchSamples.results, darkTheme = true)

    @Test
    fun loadingWithPreviousResultsPasses() = check(SearchSamples.loadingWithPrevious)

    @Test
    fun loadingWithPreviousResultsPassesInDarkTheme() = check(SearchSamples.loadingWithPrevious, darkTheme = true)

    @Test
    fun noMatchPasses() = check(SearchSamples.empty)

    @Test
    fun offlineWithRecentPassesInDarkTheme() = check(SearchSamples.offline, darkTheme = true)

    @Test
    fun errorWithRetryPasses() = check(SearchSamples.error)

    @Test
    fun useMyLocationPasses() = check(SearchSamples.recent, location = CurrentLocationState.IDLE)

    @Test
    fun locationRationalePasses() = check(SearchSamples.recent, location = CurrentLocationState.RATIONALE)

    @Test
    fun locatingPassesInDarkTheme() = check(SearchSamples.recent, darkTheme = true, location = CurrentLocationState.LOCATING)

    @Test
    fun locationBlockedPasses() = check(SearchSamples.idle, location = CurrentLocationState.PERMANENTLY_DENIED)

    @Test
    fun locationOffPassesInDarkTheme() = check(SearchSamples.idle, darkTheme = true, location = CurrentLocationState.DISABLED)

    @Test
    fun locationTimeoutPasses() = check(SearchSamples.idle, location = CurrentLocationState.TIMED_OUT)
}
