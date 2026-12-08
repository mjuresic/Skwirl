package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Keyboard focus returns to the control that opened search (SCREENS.md §0), also when the process was recreated while
 * search was open and the restored dashboard has no opener on screen yet (W-011 review item 1). Controls are activated
 * through their semantics actions: a simulated touch would switch the window to touch mode, where nothing takes focus.
 */
@OptIn(ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
class DashboardSearchReturnTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var inputMode: InputModeManager
    private var state: WeatherUiState by mutableStateOf(DashboardSamples.content)
    private val selector = hasContentDescription("Split, change place") and hasClickAction()

    private fun setHost(restoration: StateRestorationTester) {
        restoration.setContent {
            inputMode = LocalInputModeManager.current
            var searching by rememberSaveable { mutableStateOf(false) }
            // Like the navigation host: the dashboard's saved state outlives its absence while search is shown.
            val saved = rememberSaveableStateHolder()
            SkwirlTheme(reduceMotion = true) {
                if (searching) {
                    TextButton(onClick = { searching = false }) { Text("Close search") }
                } else {
                    saved.SaveableStateProvider("weather") {
                        WeatherDashboard(state = state, onRefresh = {}, onRetry = {}, onSearch = { searching = true })
                    }
                }
            }
        }
        rule.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
    }

    @Test
    fun focusReturnsToThePlaceSelector() {
        setHost(StateRestorationTester(rule))
        rule.onNode(selector).performSemanticsAction(SemanticsActions.RequestFocus)
        rule.onNode(selector).performSemanticsAction(SemanticsActions.OnClick)

        rule.onNodeWithText("Close search").performSemanticsAction(SemanticsActions.OnClick)

        rule.onNode(selector).assertIsFocused()
    }

    @Test
    fun afterProcessRecreationWithNoOpenerYetFocusWaitsForTheFirstOpener() {
        val restoration = StateRestorationTester(rule)
        setHost(restoration)
        rule.onNode(selector).performSemanticsAction(SemanticsActions.OnClick)

        // Recreated while search is open; the restored dashboard is still looking up its place (no selector, no
        // welcome button), which must not crash.
        rule.runOnIdle { state = WeatherUiState.Loading(place = null) }
        restoration.emulateSavedInstanceStateRestore()
        rule.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        rule.onNodeWithText("Close search").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()

        // No place yet: the welcome block's button is the first opener on screen and takes the focus.
        rule.runOnIdle { state = WeatherUiState.NoPlace }
        rule.onNode(hasText("Search for a place") and hasClickAction()).assertIsFocused()
    }

    @Test
    fun afterProcessRecreationFocusLandsOnTheSelectorOnceTheDefaultPlaceResolves() {
        val restoration = StateRestorationTester(rule)
        setHost(restoration)
        rule.onNode(selector).performSemanticsAction(SemanticsActions.OnClick)

        // Recreated while search is open; the new dashboard first has no place (default not resolved yet).
        rule.runOnIdle { state = WeatherUiState.Loading(place = null) }
        restoration.emulateSavedInstanceStateRestore()
        rule.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        rule.onNodeWithText("Close search").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()

        // The default place resolves: the selector appears and takes the focus that was waiting for it.
        rule.runOnIdle { state = DashboardSamples.content }
        rule.onNode(selector).assertIsFocused()
    }
}
