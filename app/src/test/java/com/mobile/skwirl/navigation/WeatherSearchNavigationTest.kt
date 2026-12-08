package com.mobile.skwirl.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import kotlinx.coroutines.flow.filter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.ZoneId

private val Split = Place("Split", ZoneId.of("Europe/Zagreb"), Coordinates.of(43.508, 16.440), "Split-Dalmatia", "Croatia")
private val Krk = Place("Krk", ZoneId.of("Europe/Zagreb"), Coordinates.of(45.027, 14.575), "Primorje-Gorski Kotar", "Croatia")

/**
 * Search on the Weather stack (ADR-0010) with the real [WeatherSearchNavigation] and stand-in screens: the real ones
 * need their Hilt view models, which these JVM tests do not have. The screens themselves, and the whole place change
 * with the real view models, are tested in :feature:weather (`WeatherSearchFlowTest`).
 */
@RunWith(RobolectricTestRunner::class)
class WeatherSearchNavigationTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navigation: SkwirlNavigationState
    private lateinit var search: WeatherSearchNavigation

    private fun setApp() {
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                navigation = rememberSkwirlNavigationState(listOf(TopLevelDestination.WEATHER))
                search = rememberWeatherSearchNavigation(navigation)
                SkwirlApp(listOf(TopLevelDestination.WEATHER), navigationState = navigation, entryProvider = entries(search))
            }
        }
    }

    private fun weatherStack() = navigation.backStacks.getValue(TopLevelDestination.WEATHER).toList()

    private fun pressBack() {
        rule.waitForIdle()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    @Test
    fun choosingAPlaceClosesSearchAndTheWeatherHomeShowsIt() {
        setApp()
        rule.onNodeWithText("Showing Zagreb").assertIsDisplayed()

        rule.onNodeWithText("Change place").performClick()
        assertEquals(listOf(WeatherKey, PlaceSearchKey), weatherStack())
        rule.onNodeWithText("Choose Split").performClick()
        rule.waitForIdle()

        assertEquals(listOf<NavKey>(WeatherKey), weatherStack())
        rule.onNodeWithText("Showing Split").assertIsDisplayed()
        assertFalse(search.placeSelections.hasPending)
    }

    @Test
    fun backFromSearchKeepsThePlace() {
        setApp()
        rule.onNodeWithText("Change place").performClick()

        pressBack()

        assertEquals(listOf<NavKey>(WeatherKey), weatherStack())
        rule.onNodeWithText("Showing Zagreb").assertIsDisplayed()
    }

    @Test
    fun openingTwiceStacksSearchOnceAndClosingTwiceNeverLeavesWeather() {
        setApp()

        rule.runOnIdle {
            search.openSearch()
            search.openSearch()
        }
        assertEquals(listOf(WeatherKey, PlaceSearchKey), weatherStack())

        // A second pick during search's exit: the latest place wins, and Weather stays.
        rule.runOnIdle {
            search.choose(Krk)
            search.choose(Split)
            search.closeSearch()
        }
        rule.waitForIdle()

        assertEquals(listOf<NavKey>(WeatherKey), weatherStack())
        rule.onNodeWithText("Showing Split").assertIsDisplayed()
    }
}

private fun entries(search: WeatherSearchNavigation): (NavKey) -> NavEntry<NavKey> =
    entryProvider {
        entry<WeatherKey> { WeatherStandIn(search) }
        entry<PlaceSearchKey> { SearchStandIn(search) }
        entry<JourneyKey> { JourneyPlaceholderScreen() }
    }

/** Takes the handed-over place the way WeatherHomeScreen does, and shows it. */
@Composable
private fun WeatherStandIn(search: WeatherSearchNavigation) {
    var shown by rememberSaveable { mutableStateOf("Zagreb") }
    val handoff = search.placeSelections
    LaunchedEffect(handoff) {
        snapshotFlow { handoff.hasPending }.filter { it }.collect { handoff.take()?.let { shown = it.name } }
    }
    Column {
        Text("Showing $shown")
        TextButton(onClick = search::openSearch) { Text("Change place") }
    }
}

@Composable
private fun SearchStandIn(search: WeatherSearchNavigation) {
    Column {
        TextButton(onClick = { search.choose(Split) }) { Text("Choose Split") }
        TextButton(onClick = search::closeSearch) { Text("Back") }
    }
}
