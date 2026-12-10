package com.mobile.skwirl.feature.weather.settings

import android.os.LocaleList
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Accessibility Test Framework checks (touch targets, labels, contrast) on the stateless Settings page, strict like
 * DashboardAccessibilityChecksTest: warnings fail too. The page is checked at the top and scrolled to the end.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 34)
class SettingsAccessibilityChecksTest {
    @get:Rule
    val rule = createComposeRule()

    private fun check(
        state: SettingsUiState,
        darkTheme: Boolean,
    ) {
        rule.enableAccessibilityChecks(
            AccessibilityValidator()
                .setRunChecksFromRootView(true)
                .setThrowExceptionFor(AccessibilityCheckResultType.WARNING),
        )
        rule.setContent {
            SkwirlTheme(darkTheme = darkTheme, reduceMotion = true) {
                Settings(
                    state,
                    SettingsActions({}, {}, {}, {}, {}),
                    versionName = "1.0",
                    applicationLocales = LocaleList.getEmptyLocaleList(),
                )
            }
        }
        rule.onRoot().tryPerformAccessibilityChecks()
        rule.onNodeWithText("Version 1.0").performScrollTo()
        rule.onRoot().tryPerformAccessibilityChecks()
        rule.onNodeWithText("Data sources").performScrollTo().performClick()
        rule.onRoot().tryPerformAccessibilityChecks()
        rule.onNodeWithContentDescription("GeoNames website, $GEONAMES_URL").performScrollTo()
        rule.onRoot().tryPerformAccessibilityChecks()
        rule.onNodeWithText("Kept on this device").performScrollTo()
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    private val ready = SettingsUiState(DiagnosticsSetting.Choice(false))

    @Test
    fun switchAndActionsPassInLightTheme() = check(ready, darkTheme = false)

    @Test
    fun switchAndActionsPassInDarkTheme() = check(ready, darkTheme = true)

    @Test
    fun defaultBuildWithoutTelemetryPasses() = check(SettingsUiState(DiagnosticsSetting.Unavailable), darkTheme = false)

    @Test
    fun inlineFailuresPassInDarkTheme() = check(ready.copy(diagnosticsFailed = true), darkTheme = true)
}
