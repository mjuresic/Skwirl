package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.PlacesSheet
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import com.mobile.skwirl.feature.weather.places.SavedPlacesActions
import com.mobile.skwirl.feature.weather.places.SavedPlacesUi
import com.mobile.skwirl.feature.weather.rememberPlacesHostState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun closingSavedPlacesReturnsKeyboardFocusToMoreOptions() {
        assertSavedPlacesReturnsFocus(MORE) {
            rule.onNodeWithContentDescription(MORE).performSemanticsAction(SemanticsActions.OnClick)
            rule.onNodeWithText("Saved places").performSemanticsAction(SemanticsActions.OnClick)
        }
    }

    @Test
    fun closingSavedPlacesReturnsKeyboardFocusToThePlaceSelector() {
        val selector = "Split, change place"
        assertSavedPlacesReturnsFocus(selector) {
            rule.onNodeWithContentDescription(selector).performSemanticsAction(SemanticsActions.OnClick)
        }
    }

    @Test
    fun overflowSheetReturnDoesNotSurviveNavigationAwayFromDashboard() {
        var dashboardVisible by mutableStateOf(true)
        var sheetOpen by mutableStateOf(false)
        lateinit var overflow: SearchOpener
        val menu = HomeMenu(onSettings = {}, onSavedPlaces = { sheetOpen = true })
        rule.setContent {
            val holder = rememberSaveableStateHolder()
            if (dashboardVisible) {
                holder.SaveableStateProvider("dashboard") {
                    overflow = checkNotNull(rememberTopBarMenu(menu, savedPlacesOpen = sheetOpen)).opener
                }
            }
        }

        rule.runOnIdle {
            overflow.openSheet(checkNotNull(menu.onSavedPlaces))
            assertTrue(overflow.isReturning)
            sheetOpen = false
            dashboardVisible = false
        }
        rule.runOnIdle { dashboardVisible = true }
        rule.runOnIdle { assertFalse(overflow.isReturning) }
    }

    @OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)
    private fun assertSavedPlacesReturnsFocus(
        opener: String,
        open: () -> Unit,
    ) {
        lateinit var inputMode: InputModeManager
        rule.setContent {
            inputMode = LocalInputModeManager.current
            SkwirlTheme(reduceMotion = true) {
                val host = rememberPlacesHostState {}
                val openSheet = { host.showSheet = true }
                WeatherDashboard(
                    DashboardSamples.content,
                    onRefresh = {},
                    onRetry = {},
                    onSearch = openSheet,
                    menu = HomeMenu(onSettings = {}, onSavedPlaces = openSheet),
                    savedPlacesOpen = host.showSheet,
                )
                if (host.showSheet) {
                    PlacesSheet(
                        state = remember { MutableStateFlow<SavedPlacesUi>(SavedPlacesUi.Loading) },
                        offline = false,
                        host = host,
                        actions = SavedPlacesActions({}, {}, { _, _ -> true }, {}, {}, { host.closeSheet() }),
                    )
                }
            }
        }
        rule.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        // Semantics activation leaves keyboard focus on Refresh. Dismissal must explicitly focus the opener.
        val refresh = rule.onNode(hasContentDescription("Refresh forecast") and hasClickAction())
        refresh.performSemanticsAction(SemanticsActions.RequestFocus).assertIsFocused()
        open()

        rule.onNodeWithContentDescription("Close saved places").performSemanticsAction(SemanticsActions.OnClick)

        rule.onNodeWithContentDescription(opener).assertIsFocused()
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
