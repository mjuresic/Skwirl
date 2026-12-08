package com.mobile.skwirl.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.icon.WeatherIcon
import com.mobile.skwirl.core.designsystem.icon.WeatherIconType
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
private val isPoliteLiveRegion = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
private val isNotLiveRegion = SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion)

@RunWith(RobolectricTestRunner::class)
class ComponentSemanticsTest {
    @get:Rule
    val rule = createComposeRule()

    private fun setThemed(content: @Composable () -> Unit) = rule.setContent { SkwirlTheme { content() } }

    private fun SemanticsNodeInteraction.assertMinTouchTarget() {
        val node = fetchSemanticsNode()
        with(node.layoutInfo.density) {
            val bounds = node.touchBoundsInRoot
            assertTrue("touch height ${bounds.height.toDp()}", bounds.height.toDp() >= 48.dp)
            assertTrue("touch width ${bounds.width.toDp()}", bounds.width.toDp() >= 48.dp)
        }
    }

    @Test
    fun sectionHeaderIsAHeading() {
        setThemed { SectionHeader(title = "7 days") }

        rule.onNodeWithText("7 days").assert(isHeading)
    }

    @Test
    fun statTileIsOneStopWithLabelValueAndUnit() {
        setThemed { StatTile(label = "Wind", value = "14", unit = "km/h", supportingText = "Gusts 31 km/h") }

        rule
            .onNodeWithText("Wind")
            .assert(hasText("14 km/h"))
            .assert(hasText("Gusts 31 km/h"))
    }

    @Test
    fun statTileSaysWhenAValueIsAbsentAndAcceptsASpokenForm() {
        setThemed {
            Column {
                StatTile(label = "Humidity", value = null, unit = "%")
                StatTile(label = "Wind", value = "14", unit = "km/h", contentDescription = "Wind 14 kilometres per hour")
            }
        }

        rule.onNodeWithText("Humidity").assert(hasText("Not available"))
        rule.onNodeWithContentDescription("Wind 14 kilometres per hour").assertIsDisplayed()
    }

    @Test
    fun everyHazardSeverityShowsItsWordAndSpeaksIt() {
        setThemed { Column { HazardLevel.entries.forEach { HazardBadge(level = it) } } }

        listOf("Low", "Caution", "High", "Unknown").forEach { word ->
            rule.onNodeWithText(word, useUnmergedTree = true).assertIsDisplayed()
            rule.onNodeWithContentDescription("Forecast risk: $word").assertIsDisplayed()
        }
    }

    @Test
    fun hazardBadgeSaysDataIsMissingOnlyForAKnownLevel() {
        setThemed {
            Column {
                HazardBadge(level = HazardLevel.CAUTION, dataMissing = true)
                HazardBadge(level = HazardLevel.UNKNOWN, dataMissing = true)
            }
        }

        rule.onNodeWithContentDescription("Forecast risk: Caution. Some data missing").assertIsDisplayed()
        rule.onNodeWithContentDescription("Forecast risk: Unknown").assertIsDisplayed()
        rule.onNodeWithText("Some data missing", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun hazardBadgeJoinsAMergedRow() {
        setThemed {
            Row(Modifier.testTag("row").semantics(mergeDescendants = true) {}) {
                HazardBadge(level = HazardLevel.HIGH)
                Text("Gusts 80 km/h")
            }
        }

        rule
            .onNodeWithTag("row")
            .assert(hasContentDescription("Forecast risk: High"))
            .assert(hasText("Gusts 80 km/h"))
    }

    @Test
    fun staleBannerShowsAgeAndTimeAndAnnouncesOnlyItsTitle() {
        setThemed { StaleBanner(ageText = "2 h ago", timeText = "12:10", onRefresh = {}) }

        rule.onNodeWithText("Out of date").assert(isPoliteLiveRegion)
        rule.onNodeWithText("Retrieved 2 h ago (12:10)").assertIsDisplayed().assert(isNotLiveRegion)
    }

    @Test
    fun staleBannerRefreshIsALargeLabelledButton() {
        var refreshes = 0
        setThemed { StaleBanner(ageText = "2 h ago", timeText = "12:10", onRefresh = { refreshes++ }) }

        rule
            .onNodeWithContentDescription("Refresh forecast")
            .assert(isButton)
            .assert(hasText("Refresh"))
            .assertHasClickAction()
            .assertIsEnabled()
            .assertTouchHeightIsEqualTo(48.dp)
            .performClick()
        rule.onNodeWithContentDescription("Refresh forecast").assertMinTouchTarget()
        assertEquals(1, refreshes)
    }

    @Test
    fun staleBannerRefreshingIsDisabledWithAStateDescription() {
        setThemed { StaleBanner(ageText = "2 h ago", timeText = "12:10", onRefresh = {}, refreshing = true) }

        rule
            .onNodeWithContentDescription("Refresh forecast")
            .assertIsNotEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Refreshing…"))
    }

    @Test
    fun failureBannerUsesTheCallersTextAndAction() {
        var retries = 0
        setThemed {
            StatusBanner(
                title = "Couldn't refresh",
                detail = "Showing forecast from 12:10.",
                iconRes = SkwirlIcons.Error,
                action = SkwirlAction(label = "Retry", onClick = { retries++ }),
                tone = BannerTone.FAILURE,
            )
        }

        rule.onNodeWithText("Couldn't refresh").assert(isPoliteLiveRegion)
        rule.onNodeWithText("Retry").assert(isButton).performClick()
        assertEquals(1, retries)
    }

    @Test
    fun errorRetryHasAnAnnouncedHeadingAndLargeButtons() {
        var retries = 0
        var others = 0
        setThemed {
            ErrorRetry(
                title = "Couldn't load the forecast",
                message = "No answer from the weather service.",
                onRetry = { retries++ },
                retryDescription = "Retry loading forecast",
                secondaryAction = SkwirlAction("Choose another place", onClick = { others++ }),
            )
        }

        rule.onNodeWithText("Couldn't load the forecast").assert(isHeading).assert(isPoliteLiveRegion)
        rule.onNodeWithText("No answer from the weather service.").assertIsDisplayed()
        rule
            .onNodeWithContentDescription("Retry loading forecast")
            .assert(isButton)
            .assertTouchHeightIsEqualTo(48.dp)
            .performClick()
        rule
            .onNodeWithText("Choose another place")
            .assert(isButton)
            .assertTouchHeightIsEqualTo(48.dp)
            .performClick()
        assertEquals(1 to 1, retries to others)
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp")
    fun errorRetryKeepsASingleColumnWidthOnWideWindows() {
        val message = "The weather service did not answer. ".repeat(10)
        setThemed { ErrorRetry(title = "Couldn't load the forecast", message = message, onRetry = {}) }

        val node = rule.onNodeWithText(message).fetchSemanticsNode()
        val root = rule.onRoot().fetchSemanticsNode()
        with(node.layoutInfo.density) {
            // VISUAL_DIRECTION.md §5: a centred column at most 360 dp wide.
            assertTrue("width ${node.size.width.toDp()}", node.size.width.toDp() <= 360.dp)
            assertEquals(root.boundsInRoot.center.x, node.boundsInRoot.center.x, 1f)
        }
    }

    @Test
    fun bannerActionSitsOnTheTitleRowOnACompactPhone() {
        // Robolectric window: 360 dp wide, so a banner with 16 dp screen margins (328 dp) keeps the action inline.
        setThemed { Box(Modifier.width(328.dp)) { StaleBanner(ageText = "2 h ago", timeText = "12:10", onRefresh = {}) } }

        val action = rule.onNodeWithText("Refresh").fetchSemanticsNode().boundsInRoot
        val title = rule.onNodeWithText("Out of date").fetchSemanticsNode().boundsInRoot
        val detail = rule.onNodeWithText("Retrieved 2 h ago (12:10)").fetchSemanticsNode().boundsInRoot
        assertTrue("action beside the text", action.left >= detail.right)
        assertEquals("label centred on the title line", title.center.y, action.center.y, 2f)
        rule.onNodeWithContentDescription("Refresh forecast").assertMinTouchTarget()
    }

    @Test
    fun bannerActionGoesBelowTheTextAtLargeFont() {
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                SkwirlTheme { StaleBanner(ageText = "2 h ago", timeText = "12:10", onRefresh = {}) }
            }
        }

        val action = rule.onNodeWithText("Refresh").fetchSemanticsNode().boundsInRoot
        val detail = rule.onNodeWithText("Retrieved 2 h ago (12:10)").fetchSemanticsNode().boundsInRoot
        assertTrue("stacked", action.top >= detail.bottom)
    }

    @Test
    fun refreshingBannerSaysSoInItsActionLabel() {
        setThemed { StaleBanner(ageText = "2 h ago", timeText = "12:10", onRefresh = {}, refreshing = true) }

        rule.onNodeWithText("Refreshing…").assertIsNotEnabled()
    }

    @Test
    fun hazardBadgeIsAtLeast32DpHigh() {
        setThemed { HazardBadge(level = HazardLevel.LOW, modifier = Modifier.testTag("badge")) }

        val badge = rule.onNodeWithTag("badge").fetchSemanticsNode()
        with(badge.layoutInfo.density) { assertTrue(badge.size.height.toDp() >= 32.dp) }
    }

    @Test
    fun statTileIsAtLeast112DpHigh() {
        setThemed { StatTile(label = "Humidity", value = "62", unit = "%", modifier = Modifier.testTag("tile")) }

        val tile = rule.onNodeWithTag("tile").fetchSemanticsNode()
        with(tile.layoutInfo.density) { assertTrue(tile.size.height.toDp() >= 112.dp) }
    }

    @Test
    fun rangeBarIsFullyDescribedBeforeItsRevealStarts() {
        setThemed { TemperatureRangeBar(low = 11f, high = 17f, scaleMin = 8f, scaleMax = 24f, revealProgress = { 0f }) }

        rule.onNodeWithContentDescription("Low 11, high 17 degrees Celsius.").assertIsDisplayed()
    }

    @Test
    fun rangeBarDescribesTheRangeAndCurrentValue() {
        setThemed { TemperatureRangeBar(low = 11.4f, high = 16.6f, scaleMin = 8f, scaleMax = 24f, current = 18f) }

        rule.onNodeWithContentDescription("Low 11, high 17 degrees Celsius. Currently forecast 18 degrees.").assertIsDisplayed()
    }

    @Test
    fun rangeBarDescriptionNamesMissingValues() {
        setThemed {
            Column {
                TemperatureRangeBar(low = null, high = 17f, scaleMin = 0f, scaleMax = 20f)
                TemperatureRangeBar(low = 1f, high = null, scaleMin = 0f, scaleMax = 20f)
                TemperatureRangeBar(low = null, high = null, scaleMin = 0f, scaleMax = 20f, current = 1f)
            }
        }

        listOf(
            "Low not available, high 17 degrees Celsius.",
            "Low 1 degree Celsius, high not available.",
            "Low not available, high not available. Currently forecast 1 degree.",
        ).forEach { rule.onNodeWithContentDescription(it).assertIsDisplayed() }
    }

    @Test
    fun rangeBarWithAMissingBoundShowsAVisibleDashInsteadOfTrackAndMarker() {
        setThemed { TemperatureRangeBar(low = null, high = 17f, scaleMin = 0f, scaleMax = 20f, current = 12f) }

        rule
            .onNode(
                hasText(MISSING_RANGE_PLACEHOLDER) and
                    hasContentDescription("Low not available, high 17 degrees Celsius. Currently forecast 12 degrees."),
            ).assertIsDisplayed()
    }

    @Test
    fun rangeBarIsAtLeast80DpAndSilentWhenTheRowSpeaksForIt() {
        setThemed {
            Row(Modifier.testTag("row").semantics(mergeDescendants = true) {}) {
                Text("Tuesday")
                TemperatureRangeBar(
                    low = 11f,
                    high = 17f,
                    scaleMin = 8f,
                    scaleMax = 24f,
                    modifier = Modifier.testTag("bar"),
                    contentDescription = null,
                )
            }
        }

        rule.onNodeWithTag("row").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        val bar = rule.onNodeWithTag("bar", useUnmergedTree = true).fetchSemanticsNode()
        with(bar.layoutInfo.density) { assertTrue(bar.size.width.toDp() >= 80.dp) }
    }

    @Test
    fun weatherIconsLoadAndAreDecorativeByDefault() {
        setThemed { Column { WeatherIconType.entries.forEach { WeatherIcon(type = it) } } }

        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)).assertDoesNotExist()
    }

    @Test
    fun weatherIconCanBeDescribed() {
        setThemed { WeatherIcon(type = WeatherIconType.RAIN, contentDescription = "Rain") }

        rule.onAllNodes(hasContentDescription("Rain")).assertCountEquals(1)
    }

    @Test
    fun actionsStayReachableAtDoubleFontScale() {
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                SkwirlTheme {
                    Column(Modifier.width(320.dp).verticalScroll(rememberScrollState())) {
                        StaleBanner(ageText = "2 h ago", timeText = "12:10", onRefresh = {})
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

        listOf("Refresh", "Retry", "Choose another place").forEach {
            rule.onNodeWithText(it).performScrollTo().assertIsDisplayed()
            rule.onNodeWithText(it).assertMinTouchTarget()
        }
    }
}
