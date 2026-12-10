package com.mobile.skwirl.feature.weather.dashboard.ui

import android.graphics.Rect
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.LinkAnnotation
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
    private var searches = 0

    /** A real tap on the mascot, then one frame (the clock is paused in the chatter tests). */
    private fun tapMascot() {
        rule.onNodeWithTag(HERO_MASCOT_TAG, useUnmergedTree = true).performClick()
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
    }

    private fun show(
        state: WeatherUiState,
        fontScale: Float = 1f,
        reduceMotion: Boolean = true,
    ) {
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                SkwirlTheme(darkTheme = false, reduceMotion = reduceMotion) {
                    WeatherDashboard(state = state, onRefresh = { refreshes++ }, onRetry = { retries++ }, onSearch = { searches++ })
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
        node("Split, change place").assert(isHeading)
    }

    @Test
    fun sectionsAreHeadings() {
        show(DashboardSamples.content)

        listOf("Next 24 hours", "7 days", "Details").forEach { rule.onNodeWithText(it).assert(isHeading) }
    }

    @Test
    fun shortForecastUsesTheSingularDayHeading() {
        val content = DashboardSamples.content
        show(content.copy(daily = content.daily.copy(days = content.daily.days.take(1))))

        rule.onNodeWithText("1 day").assert(isHeading)
        rule.onNodeWithText("7 days").assertDoesNotExist()
    }

    @Test
    fun missingWindAndGustsAreOneUnavailableReading() {
        show(DashboardSamples.expiredCoverage)

        node("Wind not available.").assertExists()
        rule.onNodeWithText("Gusts", substring = true).assertDoesNotExist()
        rule.onNodeWithText("6 days").assert(isHeading)
    }

    @Test
    fun attributionExposesOneLabelAndALabelledClickAction() {
        show(DashboardSamples.content)

        val label = "Weather data by Open-Meteo.com"
        val attribution = rule.onNodeWithText(label).performScrollTo().assertHasClickAction()
        val config = attribution.fetchSemanticsNode().config

        assertEquals(null, config.getOrNull(SemanticsProperties.ContentDescription))
        attribution.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        assertEquals("Open Open-Meteo.com website", config[SemanticsActions.OnClick].label)
        val text = config[SemanticsProperties.Text].single()
        assertEquals(label, text.text)
        val link = text.getLinkAnnotations(0, text.length).single()
        assertEquals(0, link.start)
        assertEquals(text.length, link.end)
        assertEquals("https://open-meteo.com/", (link.item as LinkAnnotation.Url).url)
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
        rule.setContent {
            SkwirlTheme(
                reduceMotion = true,
            ) { WeatherDashboard(state, onRefresh = { refreshes++ }, onRetry = {}, onSearch = {}) }
        }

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

        // With a banner, only its busy action says "Refreshing…": no second status line.
        rule.onAllNodesWithText("Refreshing…").assertCountEquals(1)
        // The progress line is drawn but has no node of its own (see refreshKeepsFullAccessibleTargetsWhileRefreshing).
        rule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertDoesNotExist()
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
        rule.onNodeWithText("Weather data by Open-Meteo.com").performScrollTo().assertMinTouchTarget()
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

        rule.onNodeWithTag(LOAD_STATUS_TAG).assert(isPoliteLiveRegion).assertContentDescriptionEquals("Loading forecast")
        rule.onNodeWithTag(SKELETON_TAG, useUnmergedTree = true).assertExists()
        node("Split, change place").assert(isHeading)
    }

    @Test
    fun emptyStateWelcomes() {
        show(DashboardSamples.empty)

        rule.onNodeWithText("Know the weather where you go").assert(isHeading)
    }

    @Test
    fun placeSelectorIsOneHeadingButtonThatOpensSearch() {
        show(DashboardSamples.content)

        val selector = node("Split, change place")
        selector.assert(isHeading).assert(hasClickAction()).assertMinTouchTarget()
        // The visible name is cleared from the merged node, so TalkBack does not read "Split" twice.
        selector.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
        selector.performClick()

        assertEquals(1, searches)
    }

    @Test
    fun welcomeBlockOffersSearch() {
        show(DashboardSamples.empty)

        rule.onNodeWithText("Search for a place").assert(hasClickAction()).performClick()

        assertEquals(1, searches)
        // No place yet: the app bar title is a plain heading, not a selector.
        rule.onNodeWithText("Weather").assert(isHeading)
        rule.onAllNodes(hasContentDescription("change place", substring = true)).assertCountEquals(0)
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
        rule.setContent { SkwirlTheme(reduceMotion = false) { WeatherDashboard(state, onRefresh = {}, onRetry = {}, onSearch = {}) } }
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

    @Test
    fun refreshingWithoutABannerShowsTheStatusLine() {
        show(DashboardSamples.content.copy(isRefreshing = true))

        rule.onAllNodesWithText("Refreshing…").assertCountEquals(1)
        rule
            .onNode(hasContentDescription("Refresh forecast") and hasClickAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Refreshing…"))
    }

    /**
     * The bounds accessibility services get, after Compose removes any part covered by a node drawn above. On device the
     * progress indicator's widened semantics bounds once cut the app bar's Refresh button to 46 dp (TouchTargetSizeCheck).
     */
    @Test
    fun refreshActionsKeepFullAccessibleTargetsWhileRefreshing() {
        var state by mutableStateOf<WeatherUiState>(DashboardSamples.refreshing)
        lateinit var view: View
        rule.setContent {
            view = LocalView.current
            SkwirlTheme(reduceMotion = true) { WeatherDashboard(state, onRefresh = {}, onRetry = {}, onSearch = {}) }
        }
        listOf(DashboardSamples.refreshing, DashboardSamples.content.copy(isRefreshing = true), DashboardSamples.content).forEach {
            state = it
            rule.waitForIdle()
            val provider = checkNotNull(view.accessibilityNodeProvider)
            rule
                .onAllNodes(hasClickAction() and (hasAnyAncestor(hasTestTag(TOP_BAR_TAG)) or hasText("Refreshing…")))
                .fetchSemanticsNodes()
                .forEach { node ->
                    val bounds = Rect().also { rect -> checkNotNull(provider.createAccessibilityNodeInfo(node.id)).getBoundsInScreen(rect) }
                    val density = view.resources.displayMetrics.density
                    assertTrue("node ${node.id} accessible height ${bounds.height() / density} dp", bounds.height() / density >= 48f)
                    assertTrue("node ${node.id} accessible width ${bounds.width() / density} dp", bounds.width() / density >= 48f)
                }
        }
    }

    @Test
    fun forecastLoadedIsAnnouncedOnceAfterLoading() {
        var state by mutableStateOf(DashboardSamples.loading)
        rule.mainClock.autoAdvance = false
        rule.setContent { SkwirlTheme(reduceMotion = true) { WeatherDashboard(state, onRefresh = {}, onRetry = {}, onSearch = {}) } }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag(LOAD_STATUS_TAG).assertContentDescriptionEquals("Loading forecast")

        rule.runOnUiThread {
            state = DashboardSamples.content
            Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag(LOAD_STATUS_TAG).assert(isPoliteLiveRegion).assertContentDescriptionEquals("Forecast loaded for Split")

        // A later update of the same place (here a refresh) announces nothing new.
        rule.runOnUiThread {
            state = DashboardSamples.stale
            Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeBy(LOADED_STATUS_TEST_MILLIS)
        rule.onNodeWithTag(LOAD_STATUS_TAG).assertDoesNotExist()
    }

    @Test
    fun cachedContentWithoutLoadingIsNotAnnounced() {
        show(DashboardSamples.content)

        rule.onNodeWithTag(LOAD_STATUS_TAG).assertDoesNotExist()
    }

    @Test
    fun hourlyHeaderReadsHeadingSummaryToggleThenHours() {
        show(DashboardSamples.content)

        fun order(node: SemanticsNodeInteraction) = node.fetchSemanticsNode().config.getOrElse(SemanticsProperties.TraversalIndex) { 0f }
        val heading = order(rule.onNodeWithText("Next 24 hours"))
        val summary = order(rule.onNodeWithText("Highest chance of precipitation: 60% at 17:00."))
        val toggle = order(rule.onNodeWithText("View as list"))
        assertTrue("heading $heading < summary $summary < toggle $toggle", heading < summary && summary < toggle)
        // The hours come after the toggle as one group, so their own order inside it cannot jump ahead.
        rule
            .onNode(
                SemanticsMatcher.expectValue(SemanticsProperties.TraversalIndex, HOURS_ORDER) and
                    SemanticsMatcher.expectValue(SemanticsProperties.IsTraversalGroup, true) and
                    hasAnyDescendant(hasTestTag(HOURLY_CHART_TAG)),
            ).assertExists()
        assertTrue(toggle < HOURS_ORDER)
    }

    @Test
    fun pinnedAppBarStaysAtTheTopWhileThePageScrolls() {
        show(DashboardSamples.content)

        rule.onNodeWithText("Details").performScrollTo()

        val bar = rule.onNodeWithTag(TOP_BAR_TAG).fetchSemanticsNode().boundsInRoot
        assertEquals(0f, bar.top)
        node("Split, change place").assert(isHeading)
    }

    @Test
    fun sheetIsAtItsFinalSizeOnTheFirstFrameWithReducedMotion() {
        var state by mutableStateOf(DashboardSamples.loading)
        rule.setContent { SkwirlTheme(reduceMotion = true) { WeatherDashboard(state, onRefresh = {}, onRetry = {}, onSearch = {}) } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        rule.runOnUiThread {
            state = DashboardSamples.content
            Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeByFrame()
        val firstFrame = rule.onNodeWithText("Details", useUnmergedTree = true).fetchSemanticsNode().positionInRoot
        rule.mainClock.advanceTimeBy(SETTLED_MILLIS)
        val settled = rule.onNodeWithText("Details", useUnmergedTree = true).fetchSemanticsNode().positionInRoot

        assertEquals(settled, firstFrame)
    }

    @Test
    fun theMascotStandsBesideAForecastAndSaysWhatItShows() {
        show(DashboardSamples.content)

        // Partly cloudy at 18 °C by day: the sunny pose, and its line is read as plain text.
        rule.onNodeWithText("Sun's out. Enjoy it!").assertExists()
        rule.onNodeWithTag(HERO_MASCOT_TAG, useUnmergedTree = true).assertExists()
        // The artwork itself is decorative: nothing under it is announced.
        val mascot = rule.onNodeWithTag(HERO_MASCOT_TAG, useUnmergedTree = true).fetchSemanticsNode()
        assertTrue(mascot.children.none { it.config.contains(SemanticsProperties.ContentDescription) })
        // The remark sits clear of the mascot, which stands on the sheet's top edge.
        val remark = rule.onNodeWithTag(MASCOT_REMARK_TAG, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(remark.right <= mascot.boundsInRoot.left)
    }

    @Test
    fun tappingTheMascotChatsThenPutsOnAShortActAndReturnsToTheWeather() {
        show(DashboardSamples.content)
        rule.mainClock.autoAdvance = false
        val mascot = rule.onNodeWithTag(HERO_MASCOT_TAG, useUnmergedTree = true)
        // A named button with a spoken action, so TalkBack users can find the easter egg too.
        mascot.assertHasClickAction().assertContentDescriptionEquals("Skwirl the squirrel")
        mascot.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        assertEquals("chat", mascot.fetchSemanticsNode().config[SemanticsActions.OnClick].label)

        tapMascot()
        rule.onNodeWithText("Hey, that tickles!").assertExists()
        // Replies are announced: the remark becomes a polite live region while the mascot chats.
        rule
            .onNodeWithTag(MASCOT_REMARK_TAG, useUnmergedTree = true)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        tapMascot()
        rule.onNodeWithText("Careful, I'm busy forecasting.").assertExists()

        tapMascot()
        rule.onNodeWithText("Okay, you asked for it…").assertExists()
        // Taps during the act are ignored; it plays line by line.
        tapMascot()
        rule.mainClock.advanceTimeBy(ACT_STEP_MILLIS)
        rule.onNodeWithText("Acorn dance, go!").assertExists()
        rule.mainClock.advanceTimeBy(ACT_STEP_MILLIS)
        rule.onNodeWithText("Forecast: 100% chance of acorns.").assertExists()

        rule.mainClock.advanceTimeBy(ACT_STEP_MILLIS * 3)
        rule.onNodeWithText("Sun's out. Enjoy it!").assertExists()
        rule
            .onNodeWithTag(MASCOT_REMARK_TAG, useUnmergedTree = true)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion))
    }

    @Test
    fun aSingleReplyGivesWayToTheWeatherAgain() {
        show(DashboardSamples.content)
        rule.mainClock.autoAdvance = false
        tapMascot()
        rule.onNodeWithText("Hey, that tickles!").assertExists()

        rule.mainClock.advanceTimeBy(REPLY_RESET_MILLIS)
        rule.onNodeWithText("Sun's out. Enjoy it!").assertExists()
    }

    @Test
    fun withLargeTextTheMascotStepsAsideButItsLineStays() {
        show(DashboardSamples.content, fontScale = 2f)

        rule.onNodeWithTag(HERO_MASCOT_TAG, useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag(MASCOT_REMARK_TAG, useUnmergedTree = true).assertExists()
    }

    @Test
    fun noHeroMascotWhileLoadingOrOnAnError() {
        var state by mutableStateOf(DashboardSamples.loading)
        rule.setContent { SkwirlTheme(reduceMotion = true) { WeatherDashboard(state, onRefresh = {}, onRetry = {}, onSearch = {}) } }

        rule.onNodeWithTag(HERO_MASCOT_TAG, useUnmergedTree = true).assertDoesNotExist()
        state = DashboardSamples.error
        rule.waitForIdle()
        rule.onNodeWithTag(HERO_MASCOT_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    private companion object {
        const val LOADED_STATUS_TEST_MILLIS = 6_000L
        const val SETTLED_MILLIS = 2_000L
        const val ACT_STEP_MILLIS = 1_800L
        const val REPLY_RESET_MILLIS = 6_100L
    }
}
