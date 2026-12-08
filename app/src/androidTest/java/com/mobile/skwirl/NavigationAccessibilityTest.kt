package com.mobile.skwirl

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.navigation.JourneyKey
import com.mobile.skwirl.navigation.JourneyPlaceholderScreen
import com.mobile.skwirl.navigation.SkwirlApp
import com.mobile.skwirl.navigation.WeatherKey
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
                SkwirlApp(enabledDestinations(journeyEnabled = true), entryProvider = shellEntries)
            }
        }

        rule.onRoot().tryPerformAccessibilityChecks()
        rule.onNode(hasText("Journey") and isSelectable()).performClick()
        rule.onRoot().tryPerformAccessibilityChecks()
    }
}

/**
 * The shell with a stand-in Weather screen: the real dashboard needs its Hilt view model, which a plain compose rule does
 * not provide. The dashboard has its own checks in :feature:weather (DashboardAccessibilityChecksTest).
 */
private val shellEntries: (NavKey) -> NavEntry<NavKey> =
    entryProvider {
        entry<WeatherKey> { WeatherStandIn() }
        entry<JourneyKey> { JourneyPlaceholderScreen() }
    }

@Composable
private fun WeatherStandIn() {
    Column {
        Text("Weather", modifier = Modifier.semantics { heading() })
        Text("Weather stand-in")
    }
}
