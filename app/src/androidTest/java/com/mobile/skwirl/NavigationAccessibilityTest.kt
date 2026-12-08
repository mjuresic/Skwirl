package com.mobile.skwirl

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.navigation.SkwirlApp
import com.mobile.skwirl.navigation.enabledDestinations
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Accessibility Test Framework checks (touch targets, labels, contrast) on the shell with Journey enabled. They need a
 * real accessibility tree, so they run on a device (API 34+). They do not replace a TalkBack walkthrough.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 34)
class NavigationAccessibilityTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun shellPassesAccessibilityChecksInLightTheme() = checkBothDestinations(darkTheme = false)

    @Test
    fun shellPassesAccessibilityChecksInDarkTheme() = checkBothDestinations(darkTheme = true)

    private fun checkBothDestinations(darkTheme: Boolean) {
        // Stricter than the default, which only fails on errors: warnings fail too (as in AccessibilityChecksTest).
        rule.enableAccessibilityChecks(
            AccessibilityValidator()
                .setRunChecksFromRootView(true)
                .setThrowExceptionFor(AccessibilityCheckResultType.WARNING),
        )
        rule.setContent {
            SkwirlTheme(darkTheme = darkTheme) {
                SkwirlApp(enabledDestinations(journeyEnabled = true))
            }
        }

        rule.onRoot().tryPerformAccessibilityChecks()
        rule.onNode(hasText("Journey") and isSelectable()).performClick()
        rule.onRoot().tryPerformAccessibilityChecks()
    }
}
