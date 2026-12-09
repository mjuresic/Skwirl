package com.mobile.skwirl.feature.weather

import androidx.activity.ComponentActivity
import androidx.activity.FullyDrawnReporter
import androidx.activity.FullyDrawnReporterOwner
import androidx.activity.compose.LocalFullyDrawnReporterOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.dashboard.DashboardHarness
import com.mobile.skwirl.feature.weather.dashboard.Kathmandu
import com.mobile.skwirl.feature.weather.dashboard.Zagreb
import com.mobile.skwirl.feature.weather.dashboard.emptySnapshot
import com.mobile.skwirl.feature.weather.dashboard.forecast
import com.mobile.skwirl.feature.weather.dashboard.snapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WeatherFullyDrawnTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    // The activity's reporter reports on the next real draw, which Robolectric does not guarantee. A reporter with a
    // direct executor makes the composition's report decision observable deterministically.
    private var reportedCallbacks = 0
    private val reporter = FullyDrawnReporter(executor = { it.run() }) { reportedCallbacks++ }
    private val owner =
        object : FullyDrawnReporterOwner {
            override val fullyDrawnReporter = reporter
        }

    @Test
    fun reportsFullyDrawnOnceOnlyWhenDashboardContentFirstShows() {
        val dispatcher = UnconfinedTestDispatcher()
        val harness = DashboardHarness(dispatcher)
        val viewModel = harness.viewModel(presentationDispatcher = dispatcher)
        val restoration = StateRestorationTester(rule)

        restoration.setContent {
            CompositionLocalProvider(LocalFullyDrawnReporterOwner provides owner) {
                SkwirlTheme(reduceMotion = true) {
                    WeatherHomeScreen(
                        onSearch = {},
                        viewModel = viewModel,
                        welcomeLocation = {},
                    )
                }
            }
        }
        rule.waitForIdle()

        // Loading state: must NOT call reportFullyDrawn().
        assertFalse(reporter.isFullyDrawnReported)
        assertEquals(0, reportedCallbacks)

        // Error state: still not dashboard content, must NOT call reportFullyDrawn().
        harness.fake.emitSnapshot(emptySnapshot(place = Zagreb, lastError = WeatherError.Network(NetworkFailureKind.OFFLINE)))
        rule.waitForIdle()
        assertFalse(reporter.isFullyDrawnReported)
        assertEquals(0, reportedCallbacks)

        // First Content state: calls reportFullyDrawn() once.
        harness.fake.emitSnapshot(snapshot(forecast(place = Zagreb)))
        rule.waitForIdle()
        assertTrue(reporter.isFullyDrawnReported)
        assertEquals(1, reportedCallbacks)

        // Refreshing, switching places (Loading -> Content), and saved-state restoration must NOT call reportFullyDrawn() again.
        harness.fake.emitSnapshot(snapshot(forecast(place = Zagreb), isRefreshing = true))
        rule.waitForIdle()
        viewModel.selectPlace(Kathmandu)
        rule.waitForIdle()
        harness.fake.emitSnapshot(snapshot(forecast(place = Kathmandu)))
        rule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()

        assertEquals(1, reportedCallbacks)
    }

    @Test
    fun firstRunWelcomeReportsFullyDrawnOnceAndContentDoesNotReportAgain() {
        val dispatcher = UnconfinedTestDispatcher()
        val harness = DashboardHarness(dispatcher)
        val viewModel = harness.viewModel(defaultPlace = { null }, presentationDispatcher = dispatcher)

        rule.setContent {
            CompositionLocalProvider(LocalFullyDrawnReporterOwner provides owner) {
                SkwirlTheme(reduceMotion = true) {
                    WeatherHomeScreen(
                        onSearch = {},
                        viewModel = viewModel,
                        welcomeLocation = {},
                    )
                }
            }
        }
        rule.waitForIdle()
        // The welcome block is the first meaningful screen on a first run.
        assertTrue(reporter.isFullyDrawnReported)
        assertEquals(1, reportedCallbacks)

        viewModel.selectPlace(Zagreb)
        harness.fake.emitSnapshot(snapshot(forecast(place = Zagreb)))
        rule.waitForIdle()
        assertEquals(1, reportedCallbacks)
    }
}
