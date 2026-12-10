package com.mobile.skwirl.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Settings on the Weather and Journey stacks (ADR-0010) with stand-in screens, as in [WeatherSearchNavigationTest]. */
@RunWith(RobolectricTestRunner::class)
class SettingsNavigationTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navigation: SkwirlNavigationState

    private fun setApp(destinations: List<TopLevelDestination> = listOf(TopLevelDestination.WEATHER)) {
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                navigation = rememberSkwirlNavigationState(destinations)
                SkwirlApp(destinations, navigationState = navigation, entryProvider = entries())
            }
        }
    }

    private fun entries(): (NavKey) -> NavEntry<NavKey> =
        entryProvider {
            entry<WeatherKey> { TextButton(onClick = { navigation.navigate(SettingsKey) }) { Text("Open settings") } }
            entry<SettingsKey> { Text("Settings stand-in") }
            entry<JourneyKey> { TextButton(onClick = { navigation.navigate(JourneySettingsKey) }) { Text("Journey settings") } }
            entry<JourneySettingsKey> { Text("Journey settings stand-in") }
        }

    private fun weatherStack() = navigation.backStacks.getValue(TopLevelDestination.WEATHER).toList()

    private fun journeyStack() = navigation.backStacks.getValue(TopLevelDestination.JOURNEY).toList()

    @Test
    fun settingsOpensOnTopOfWeatherAndBackReturns() {
        setApp()

        rule.onNodeWithText("Open settings").performClick()
        rule.onNodeWithText("Settings stand-in").assertIsDisplayed()
        assertEquals(listOf(WeatherKey, SettingsKey), weatherStack())

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()

        assertEquals(listOf<NavKey>(WeatherKey), weatherStack())
        rule.onNodeWithText("Open settings").assertIsDisplayed()
    }

    /** V-013: Settings opens from Journey on Journey's own stack, so changing the language never leaves the trip. */
    @Test
    fun settingsOpensOnTopOfJourneyAndBackReturnsToJourney() {
        setApp(listOf(TopLevelDestination.WEATHER, TopLevelDestination.JOURNEY))
        rule.runOnUiThread { navigation.select(TopLevelDestination.JOURNEY) }

        rule.onNodeWithText("Journey settings").performClick()
        rule.onNodeWithText("Journey settings stand-in").assertIsDisplayed()
        assertEquals(listOf(JourneyKey, JourneySettingsKey), journeyStack())
        assertEquals(listOf<NavKey>(WeatherKey), weatherStack())

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()

        assertEquals(listOf<NavKey>(JourneyKey), journeyStack())
        assertEquals(TopLevelDestination.JOURNEY, navigation.selected)
        rule.onNodeWithText("Journey settings").assertIsDisplayed()
    }
}
