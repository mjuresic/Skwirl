package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Accessibility Test Framework checks (touch targets, labels, contrast) on the stateless dashboard, API 34+ device or
 * emulator. Instrumented on purpose: under Robolectric ATF never sees the Compose nodes (docs/ACCESSIBILITY.md §3). Strict
 * like core/designsystem AccessibilityChecksTest: warnings fail too. Not a substitute for a TalkBack walkthrough.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 34)
class DashboardAccessibilityChecksTest {
    @get:Rule
    val rule = createComposeRule()

    private fun check(
        state: WeatherUiState,
        darkTheme: Boolean = false,
    ) {
        rule.enableAccessibilityChecks(
            AccessibilityValidator()
                .setRunChecksFromRootView(true)
                .setThrowExceptionFor(AccessibilityCheckResultType.WARNING),
        )
        rule.setContent {
            SkwirlTheme(darkTheme = darkTheme, reduceMotion = true) {
                WeatherDashboard(state = state, onRefresh = {}, onRetry = {}, onSearch = {}, menu = HomeMenu(onSettings = {}))
            }
        }
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun welcomePassesInLightTheme() = check(DashboardSamples.empty)

    @Test
    fun welcomePassesInDarkTheme() = check(DashboardSamples.empty, darkTheme = true)

    @Test
    fun contentPassesInLightTheme() = check(DashboardSamples.content)

    @Test
    fun contentPassesInDarkTheme() = check(DashboardSamples.content, darkTheme = true)

    @Test
    fun nightContentPassesInDarkTheme() = check(DashboardSamples.night, darkTheme = true)

    @Test
    fun staleContentPasses() = check(DashboardSamples.stale)

    @Test
    fun refreshingContentPasses() = check(DashboardSamples.refreshing)

    @Test
    fun errorWithRetryPasses() = check(DashboardSamples.error)

    @Test
    fun offlineErrorPassesInDarkTheme() = check(DashboardSamples.offlineError, darkTheme = true)

    @Test
    fun missingValuesPass() = check(DashboardSamples.partial)

    @Test
    fun offlineContentPasses() = check(DashboardSamples.offline)

    @Test
    fun expiredCoveragePasses() = check(DashboardSamples.expiredCoverage)
}
