package com.mobile.skwirl.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Accessibility Test Framework checks on a device or emulator, API 34+. Instrumented on purpose: under Robolectric ATF
 * stops at `AndroidComposeView`, never sees the Compose nodes and reports every check as NOT_RUN.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 34)
class AccessibilityChecksTest {
    @get:Rule
    val rule = createComposeRule()

    private fun check(content: @Composable () -> Unit) {
        // Stricter than the default, which only fails on errors: warnings fail too.
        rule.enableAccessibilityChecks(
            AccessibilityValidator()
                .setRunChecksFromRootView(true)
                .setThrowExceptionFor(AccessibilityCheckResultType.WARNING),
        )
        rule.setContent(content)
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    /** Guards against the checks silently doing nothing: an unlabelled clickable box must be reported. */
    @Test
    fun checksReportAnUnlabelledControl() {
        val failure =
            assertThrows(Throwable::class.java) {
                check { Box(Modifier.size(48.dp).clickable {}) }
            }

        assertTrue(failure.stackTraceToString(), "SpeakableTextPresentCheck" in failure.stackTraceToString())
    }

    @Composable
    private fun AllComponents() {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(title = "Details")
            StatTile(label = "Humidity", value = "62", unit = "%")
            HazardLevel.entries.forEach { HazardBadge(level = it) }
            StaleBanner(ageText = "2 h ago", timeText = "12:10", onRefresh = {})
            StatusBanner(
                title = "Couldn't refresh",
                detail = "Showing forecast from 12:10.",
                iconRes = SkwirlIcons.Error,
                action = SkwirlAction(label = "Retry", onClick = {}),
                tone = BannerTone.FAILURE,
            )
            TemperatureRangeBar(low = 12f, high = 21f, scaleMin = 8f, scaleMax = 24f)
        }
    }

    @Test
    fun componentsPassInLightTheme() {
        check { SkwirlTheme(darkTheme = false) { Surface { AllComponents() } } }
    }

    @Test
    fun componentsPassInDarkTheme() {
        check { SkwirlTheme(darkTheme = true) { Surface { AllComponents() } } }
    }

    @Test
    fun errorRetryPasses() {
        check {
            SkwirlTheme {
                Surface {
                    ErrorRetry(
                        title = "Couldn't load the forecast",
                        message = "No answer from the weather service.",
                        onRetry = {},
                        secondaryAction = SkwirlAction("Choose another place", onClick = {}),
                    )
                }
            }
        }
    }
}
