package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The layout tier follows the window size class, not the width left beside the navigation rail (TOKENS.md §6). The
 * shell is stood in for by an 80 dp rail beside the dashboard, as the app's rail takes about that much.
 */
@RunWith(RobolectricTestRunner::class)
class DashboardWindowClassTest {
    @get:Rule
    val rule = createComposeRule()

    private fun showBesideRail() {
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                Row {
                    Spacer(Modifier.width(RAIL).fillMaxHeight())
                    WeatherDashboard(state = DashboardSamples.content, onRefresh = {}, onRetry = {}, onSearch = {})
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w599dp-h900dp")
    fun compactWindowUsesTheCompactHero() {
        showBesideRail()

        rule.onNodeWithTag(HERO_COMPACT_TAG).assertExists()
    }

    @Test
    @Config(qualifiers = "w600dp-h900dp")
    fun mediumWindowUsesTheWideHeroAlthoughTheRailLeavesLessThan600() {
        showBesideRail()

        rule.onNodeWithTag(HERO_WIDE_TAG).assertExists()
    }

    @Test
    @Config(qualifiers = "w840dp-h900dp")
    fun expandedWindowStacksDaysAndDetailsWhenTwoColumnsDoNotFit() {
        showBesideRail()

        rule.onNodeWithTag(HERO_WIDE_TAG).assertExists()
        // Unclipped positions: Details may be below the fold.
        val days = rule.onNodeWithText("7 days").fetchSemanticsNode().positionInRoot
        val details = rule.onNodeWithText("Details").fetchSemanticsNode().positionInRoot
        assertTrue("Details $details below 7 days $days", details.y > days.y && details.x == days.x)
    }

    @Test
    @Config(qualifiers = "w1280dp-h900dp")
    fun wideExpandedWindowPutsDaysAndDetailsSideBySide() {
        showBesideRail()

        val days = rule.onNodeWithText("7 days").fetchSemanticsNode().positionInRoot
        val details = rule.onNodeWithText("Details").fetchSemanticsNode().positionInRoot
        assertTrue("Details $details beside 7 days $days", details.x > days.x && details.y == days.y)
    }

    private companion object {
        val RAIL = 80.dp
    }
}
