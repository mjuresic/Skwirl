package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.dashboard.BannerKind
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
private val isPoliteLiveRegion = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

/** The Weather home on the JVM: every state, the semantics TalkBack reads, the hourly toggle, banners and large text. */
@RunWith(RobolectricTestRunner::class)
class WeatherDashboardUiTest {
    @get:Rule
    val rule = createComposeRule()

    private var refreshes = 0
    private var retries = 0

    private fun show(
        state: WeatherUiState,
        fontScale: Float = 1f,
        reduceMotion: Boolean = true,
    ) {
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                SkwirlTheme(darkTheme = false, reduceMotion = reduceMotion) {
                    WeatherDashboard(state = state, onRefresh = { refreshes++ }, onRetry = { retries++ })
                }
            }
        }
    }

    private fun node(description: String) = rule.onNode(hasContentDescription(description), useUnmergedTree = false)

    private fun SemanticsNodeInteraction.assertMinTouchTarget() {
        val semantics = fetchSemanticsNode()
        with(semantics.layoutInfo.density) {
            val bounds = semantics.touchBoundsInRoot
            assertTrue("touch height ${bounds.height.toDp()}", bounds.height.toDp() >= 48.dp)
            assertTrue("touch width ${bounds.width.toDp()}", bounds.width.toDp() >= 48.dp)
        }
    }

    @Test
    fun heroIsOneConciseSummaryAndProvenanceIsSeparate() {
        show(DashboardSamples.content)

        node(
            "Forecast: 18 degrees Celsius, partly cloudy, feels like 16. High 19, low 11. Local time 14:20, Mon 7 Dec.",
        ).assertExists()
        node("Forecast for 14:00. Retrieved 14:17. Source Open-Meteo. Times are local to Split.").assertExists()
        rule.onNodeWithText("Split").assert(isHeading)
    }

    @Test
    fun sectionsAreHeadings() {
        show(DashboardSamples.content)

        listOf("Next 24 hours", "7 days", "Details").forEach { rule.onNodeWithText(it).assert(isHeading) }
    }

    @Test
    fun everyHourIsOneNodeWithTimeConditionUnitAndChance() {
        show(DashboardSamples.content)

        rule
            .onAllNodes(
                hasAnyAncestor(hasTestTag(HOURLY_CHART_TAG)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription),
            ).assertCountEquals(24)
        node("Now, 14:00, partly cloudy, 18 degrees Celsius, 10 percent chance of precipitation.").assertExists()
        node("17:00, light rain, 16 degrees Celsius, 60 percent chance of precipitation.").assertExists()
        node("Tomorrow 00:00, mainly clear, 12 degrees Celsius, 0 percent chance of precipitation.").assertExists()
        rule.onNodeWithText("Highest chance of precipitation: 60% at 17:00.").assertExists()
    }

    @Test
    fun toggleSwitchesToTheListWithTheSameHourTexts() {
        show(DashboardSamples.content)

        rule.onNodeWithText("View as list").performScrollTo().performClick()

        rule.onNodeWithTag(HOURLY_LIST_TAG).assertExists()
        rule.onNodeWithTag(HOURLY_CHART_TAG).assertDoesNotExist()
        rule.onNodeWithText("View as chart").assertExists()
        node("17:00, light rain, 16 degrees Celsius, 60 percent chance of precipitation.").assertExists()

        rule.onNodeWithText("View as chart").performScrollTo().performClick()
        rule.onNodeWithTag(HOURLY_CHART_TAG).assertExists()
    }

    @Test
    fun largeFontDefaultsToTheListAndTwoLineDayRows() {
        show(DashboardSamples.content, fontScale = 2f)

        rule.onNodeWithTag(HOURLY_LIST_TAG).assertExists()
        rule.onNodeWithText("View as chart").assertExists()
        val today =
            node(
                "Today, partly cloudy, low 11, high 19 degrees Celsius, 60 percent chance of precipitation. Currently forecast 18 degrees.",
            )
        val semantics = today.fetchSemanticsNode()
        val height = with(semantics.layoutInfo.density) { semantics.size.height.toDp() }
        // One line of 200 % body text is about 48 dp; the row holds two lines and their padding.
        assertTrue("two-line day row height $height", height > 100.dp)
    }

    @Test
    fun dayRowsSpeakTheirValuesAndTodayAddsTheCurrentTemperature() {
        show(DashboardSamples.content)

        node("Today, partly cloudy, low 11, high 19 degrees Celsius, 60 percent chance of precipitation. Currently forecast 18 degrees.")
            .assertExists()
        node("Tuesday, rain, low 10, high 17 degrees Celsius, 80 percent chance of precipitation.").assertExists()
        node("Wednesday, condition not available, low not available, high not available, chance of precipitation not available.")
            .assertExists()
    }

    @Test
    fun detailTilesAreOneNodeEachWithUnitsInWords() {
        show(DashboardSamples.content)

        node("Humidity 62 percent.").assertExists()
        node("Wind 14 kilometres per hour, gusts 31 kilometres per hour.").assertExists()
        node("Visibility 10 kilometres at 14:00.").assertExists()
        node("Sunrise 07:02, sunset 16:16.").assertExists()
        rule.onNodeWithText("UV", substring = true).assertDoesNotExist()
    }

    @Test
    fun missingValuesAreSpokenAsNotAvailable() {
        show(DashboardSamples.partial)

        node("16:00, condition not available, temperature not available, chance of precipitation not available.").assertExists()
        node("Humidity not available.").assertExists()
        node("Visibility not available.").assertExists()
        rule
            .onNode(hasContentDescription("Forecast: 18 degrees Celsius, condition unknown, feels like not available.", substring = true))
            .assertExists()
        rule.onNodeWithText("Highest chance", substring = true).assertDoesNotExist()
    }

    @Test
    fun staleBannerTitleIsTheLiveRegionAndRefreshWorks() {
        show(DashboardSamples.stale)

        rule.onNodeWithText("Out of date").assert(isPoliteLiveRegion)
        rule.onNodeWithText("Retrieved 2 h ago (12:10)").assertExists()
        rule.onNode(hasText("Refresh") and hasClickAction()).performClick()
        assertEquals(1, refreshes)
    }

    @Test
    fun offlineAndFailedBannersHaveTheirOwnWords() {
        var state by mutableStateOf<WeatherUiState>(DashboardSamples.offline)
        rule.setContent { SkwirlTheme(reduceMotion = true) { WeatherDashboard(state, onRefresh = { refreshes++ }, onRetry = {}) } }

        rule.onNodeWithText("Offline").assert(isPoliteLiveRegion)
        rule.onNodeWithText("Showing forecast retrieved 2 h ago (12:10)").assertExists()

        state =
            DashboardSamples.stale.copy(
                bannerMessage = DashboardSamples.stale.bannerMessage?.copy(kind = BannerKind.REFRESH_FAILED),
            )
        rule.onNodeWithText("Couldn’t refresh").assert(isPoliteLiveRegion)
        rule.onNodeWithText("Showing forecast from 12:10.").assertExists()
        rule.onNodeWithContentDescription("Retry refreshing forecast").performClick()
        assertEquals(1, refreshes)
    }

    @Test
    fun refreshingDisablesBothRefreshActions() {
        show(DashboardSamples.refreshing)

        // The status line and the banner action both say "Refreshing…" (StaleBanner labels its busy action since W-021).
        assertTrue(rule.onAllNodesWithText("Refreshing…").fetchSemanticsNodes().isNotEmpty())
        val actions =
            rule
                .onAllNodes(hasContentDescription("Refresh forecast") and hasClickAction())
                .fetchSemanticsNodes()
        assertEquals(2, actions.size)
        actions.forEach { assertTrue(SemanticsProperties.Disabled in it.config) }
    }

    @Test
    fun refreshButtonIsLabelledAndLargeEnough() {
        show(DashboardSamples.content)

        val button = rule.onNode(hasContentDescription("Refresh forecast") and hasClickAction())
        button.assertIsEnabled().assertMinTouchTarget()
        button.performClick()
        assertEquals(1, refreshes)
        rule.onNodeWithText("View as list").assertMinTouchTarget()
        rule.onNodeWithContentDescription("Weather data by Open-Meteo.com").performScrollTo().assertMinTouchTarget()
    }

    @Test
    fun errorShowsTheCauseAndRetries() {
        show(DashboardSamples.error)

        rule.onNodeWithText("Couldn’t load the forecast").assert(isHeading)
        rule.onNodeWithText("The weather service is having problems. Try again in a few minutes.").assertExists()
        rule.onNodeWithContentDescription("Retry loading forecast").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun offlineWithoutCacheNamesThePlace() {
        show(DashboardSamples.offlineError)

        rule.onNodeWithText("You’re offline").assert(isHeading)
        rule.onNodeWithText("No saved forecast for Split.").assertExists()
    }

    @Test
    fun loadingAnnouncesAndShowsAStaticSkeleton() {
        show(DashboardSamples.loading)

        rule.onNodeWithText("Loading forecast").assert(isPoliteLiveRegion)
        rule.onNodeWithTag(SKELETON_TAG, useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Split").assert(isHeading)
    }

    @Test
    fun emptyStateWelcomes() {
        show(DashboardSamples.empty)

        rule.onNodeWithText("Know the weather where you go").assert(isHeading)
    }

    @Test
    fun contentIsCompleteOnTheFirstFrameWithReducedMotion() {
        rule.mainClock.autoAdvance = false
        show(DashboardSamples.content, reduceMotion = true)
        rule.mainClock.advanceTimeByFrame()

        node("17:00, light rain, 16 degrees Celsius, 60 percent chance of precipitation.").assertExists()
        node("Tuesday, rain, low 10, high 17 degrees Celsius, 80 percent chance of precipitation.").assertExists()
    }

    @Test
    fun heroDescriptionFollowsTheNewValueDuringTheChange() {
        var state by mutableStateOf<WeatherUiState>(DashboardSamples.content)
        rule.setContent { SkwirlTheme(reduceMotion = false) { WeatherDashboard(state, onRefresh = {}, onRetry = {}) } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        val warmer =
            DashboardSamples.content.copy(
                hero =
                    DashboardSamples.content.hero.copy(
                        conditions =
                            DashboardSamples.content.hero.conditions
                                ?.copy(temperature = DashboardSamples.temperature(20.0)),
                    ),
            )
        rule.runOnUiThread {
            state = warmer
            Snapshot.sendApplyNotifications()
        }
        // A few frames into the 200 ms slide: the outgoing value is still drawn, but only the new one is spoken.
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        node("Forecast: 20 degrees Celsius, partly cloudy, feels like 16. High 19, low 11. Local time 14:20, Mon 7 Dec.").assertExists()
    }

    @Test
    fun enabledActionsStayEnabledWithoutRefresh() {
        show(DashboardSamples.stale)

        rule.onNode(hasText("Refresh") and hasClickAction()).assertIsEnabled()
    }

    @Test
    fun bannerActionIsDisabledWhileRefreshing() {
        show(DashboardSamples.refreshing)

        rule.onNode(hasText("Refreshing…") and hasClickAction()).assertIsNotEnabled()
    }
}
