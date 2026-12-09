package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val MORE = "More options"

/** The app bar's overflow, the way to Settings (SCREENS.md §0). */
@RunWith(RobolectricTestRunner::class)
class DashboardMenuTest {
    @get:Rule
    val rule = createComposeRule()

    private val opened = mutableListOf<String>()

    private fun setContent(
        state: WeatherUiState,
        menu: HomeMenu?,
    ) {
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                WeatherDashboard(state, onRefresh = {}, onRetry = {}, onSearch = {}, menu = menu)
            }
        }
    }

    private val both = HomeMenu(onSettings = { opened += "settings" }, onSavedPlaces = { opened += "places" })

    @Test
    fun theOverflowIsALabelledTargetOfAtLeast48dpThatOpensSettingsAndSavedPlaces() {
        setContent(DashboardSamples.content, both)
        val node = rule.onNodeWithContentDescription(MORE).fetchSemanticsNode()
        with(node.layoutInfo.density) {
            assertTrue(node.touchBoundsInRoot.width.toDp() >= 48.dp && node.touchBoundsInRoot.height.toDp() >= 48.dp)
        }

        rule.onNodeWithContentDescription(MORE).performClick()
        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithContentDescription(MORE).performClick()
        rule.onNodeWithText("Saved places").performClick()

        assertEquals(listOf("settings", "places"), opened)
        rule.onAllNodesWithText("Settings").assertCountEquals(0)
    }

    @Test
    fun settingsIsReachableWithoutAPlace() {
        setContent(WeatherUiState.NoPlace, both)

        rule.onNodeWithContentDescription(MORE).assertIsDisplayed()
    }

    @Test
    fun settingsIsReachableWhileLoadingAndOnAnError() {
        setContent(DashboardSamples.error, both)

        rule.onNodeWithContentDescription(MORE).assertIsDisplayed()
    }

    @Test
    fun besideTheListPaneTheOverflowOffersOnlySettings() {
        setContent(DashboardSamples.content, HomeMenu(onSettings = {}))

        rule.onNodeWithContentDescription(MORE).performClick()

        rule.onNodeWithText("Settings").assertIsDisplayed()
        rule.onAllNodesWithText("Saved places").assertCountEquals(0)
    }

    @Test
    fun withoutAMenuThereIsNoOverflow() {
        setContent(DashboardSamples.content, menu = null)

        rule.onAllNodesWithContentDescription(MORE).assertCountEquals(0)
    }
}
