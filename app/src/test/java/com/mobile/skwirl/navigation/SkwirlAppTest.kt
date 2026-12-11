package com.mobile.skwirl.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val WEATHER_TEXT = "Weather stand-in"
private const val JOURNEY_TEXT = "Journey stand-in"

private val BothDestinations = enabledDestinations(journeyEnabled = true)

@Serializable
data object DetailKey : NavKey

/** The navigation shell (ADR-0010) on the JVM: switching, back, saved state, adaptive layout and keyboard use. */
@RunWith(RobolectricTestRunner::class)
class SkwirlAppTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun item(label: String) = rule.onNode(hasText(label) and isSelectable())

    private fun setApp(destinations: List<TopLevelDestination> = BothDestinations) =
        rule.setContent { SkwirlTheme { SkwirlApp(destinations, entryProvider = shellEntries) } }

    private fun pressBack() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    /** False means back is left to the system, which predictive back-to-home relies on. */
    private fun appHandlesBack(): Boolean {
        rule.waitForIdle()
        return rule.runOnUiThread { rule.activity.onBackPressedDispatcher.hasEnabledCallbacks() }
    }

    @Test
    fun journeyIsHiddenByDefaultAndASingleDestinationHasNoNavigation() {
        assertEquals(listOf(TopLevelDestination.WEATHER), enabledDestinations(journeyEnabled = false))

        setApp(enabledDestinations(journeyEnabled = false))

        rule.onNodeWithText(WEATHER_TEXT).assertIsDisplayed()
        rule.onAllNodes(isSelectable()).assertCountEquals(0)
        rule.onAllNodesWithText("Journey").assertCountEquals(0)
    }

    @Test
    fun destinationTitleIsAHeading() {
        setApp(enabledDestinations(journeyEnabled = false))

        rule.onNodeWithText("Weather").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun itemsSwitchDestinationAndExposeSelection() {
        setApp()
        item("Weather").assertIsSelected().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        item("Journey").assertIsNotSelected()

        item("Journey").performClick()

        item("Journey").assertIsSelected()
        item("Weather").assertIsNotSelected()
        rule.onNodeWithText(JOURNEY_TEXT).assertIsDisplayed()
        rule.onNodeWithText(WEATHER_TEXT).assertDoesNotExist()
    }

    @Test
    fun itemsAreAtLeast48dp() {
        setApp()

        listOf("Weather", "Journey").forEach { item(it).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp) }
    }

    @Test
    fun backFromJourneyReturnsToWeatherAndFromWeatherLeavesTheApp() {
        setApp()
        assertFalse(appHandlesBack())
        item("Journey").performClick()
        assertTrue(appHandlesBack())

        pressBack()

        item("Weather").assertIsSelected()
        rule.onNodeWithText(WEATHER_TEXT).assertIsDisplayed()
        assertFalse(appHandlesBack())
    }

    @Test
    fun selectedDestinationAndBackStackAreRestored() {
        val restoration = StateRestorationTester(rule)
        restoration.setContent { SkwirlTheme { SkwirlApp(BothDestinations, entryProvider = shellEntries) } }
        item("Journey").performClick()

        restoration.emulateSavedInstanceStateRestore()

        item("Journey").assertIsSelected()
        rule.onNodeWithText(JOURNEY_TEXT).assertIsDisplayed()
        pressBack()
        item("Weather").assertIsSelected()
    }

    @Test
    fun restoredSelectionOfADisabledDestinationFallsBackToWeather() {
        var destinations by mutableStateOf(BothDestinations)
        val restoration = StateRestorationTester(rule)
        restoration.setContent { SkwirlTheme { SkwirlApp(destinations, entryProvider = shellEntries) } }
        item("Journey").performClick()
        rule.runOnIdle { destinations = enabledDestinations(journeyEnabled = false) }

        restoration.emulateSavedInstanceStateRestore()

        rule.onNodeWithText(WEATHER_TEXT).assertIsDisplayed()
        assertFalse(appHandlesBack())
    }

    @Test
    fun eachDestinationKeepsItsScreensAndStateAcrossSwitchingAndRestore() {
        lateinit var navigation: SkwirlNavigationState
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            SkwirlTheme {
                navigation = rememberSkwirlNavigationState(BothDestinations)
                SkwirlApp(BothDestinations, navigationState = navigation, entryProvider = countingEntries)
            }
        }
        item("Journey").performClick()
        rule.onNodeWithText("journey 0").performClick()
        rule.runOnIdle { navigation.navigate(DetailKey) }
        rule.onNodeWithText("detail 0").performClick()

        item("Weather").performClick()
        rule.onNodeWithText("weather 0").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        item("Journey").performClick()

        rule.onNodeWithText("detail 1").assertIsDisplayed()
        pressBack()
        rule.onNodeWithText("journey 1").assertIsDisplayed()
        item("Journey").assertIsSelected()
    }

    @Test
    fun selectingTheCurrentDestinationReturnsToItsFirstScreen() {
        lateinit var navigation: SkwirlNavigationState
        rule.setContent {
            SkwirlTheme {
                navigation = rememberSkwirlNavigationState(BothDestinations)
                SkwirlApp(BothDestinations, navigationState = navigation, entryProvider = countingEntries)
            }
        }
        rule.runOnIdle { navigation.navigate(DetailKey) }
        rule.onNodeWithText("detail 0").assertIsDisplayed()

        item("Weather").performClick()

        rule.onNodeWithText("weather 0").assertIsDisplayed()
        assertFalse(appHandlesBack())
    }

    @Test
    fun compactWidthPutsTheItemsInARowAtTheBottom() {
        setApp()

        val weather = item("Weather").getBoundsInRoot()
        val journey = item("Journey").getBoundsInRoot()
        assertEquals(weather.top, journey.top)
        assertTrue(weather.right <= journey.left)
        assertTrue(weather.top > rule.onRoot().getBoundsInRoot().height / 2)
        assertTrue("room for the focus ring at the screen edge: $weather", weather.left >= 5.dp)
    }

    @Test
    @Config(qualifiers = "w700dp-h900dp-xhdpi")
    fun mediumWidthPutsTheItemsInARailAtTheStart() = assertRail()

    @Test
    @Config(qualifiers = "w900dp-h400dp-land-xhdpi")
    fun wideShortWindowAlsoUsesTheRail() = assertRail()

    @Test
    @Config(qualifiers = "w900dp-h400dp-land-xhdpi")
    fun railLabelsStayOnOneLineAtLargeFont() = assertLabelsOnOneLine()

    @Test
    fun barLabelsStayOnOneLineAtLargeFont() = assertLabelsOnOneLine()

    private fun assertLabelsOnOneLine() {
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                SkwirlTheme { SkwirlApp(BothDestinations, entryProvider = shellEntries) }
            }
        }

        listOf("Weather", "Journey").forEach { label ->
            val layouts = mutableListOf<TextLayoutResult>()
            rule
                .onNode(hasText(label) and hasAnyAncestor(isSelectable()), useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals("$label lines", 1, layouts.single().lineCount)
        }
    }

    private fun assertRail() {
        setApp()

        val weather = item("Weather").getBoundsInRoot()
        val journey = item("Journey").getBoundsInRoot()
        assertTrue("$weather above $journey", weather.bottom <= journey.top)
        assertTrue("$journey at the start edge", journey.right < 200.dp)
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun keyboardCanMoveBetweenItemsAndActivateOne() {
        lateinit var inputMode: InputModeManager
        rule.setContent {
            inputMode = LocalInputModeManager.current
            SkwirlTheme { SkwirlApp(BothDestinations, entryProvider = shellEntries) }
        }
        rule.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        item("Weather").performSemanticsAction(SemanticsActions.RequestFocus)

        rule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        item("Journey").assertIsFocused()
        rule.onRoot().performKeyInput { pressKey(Key.Enter) }

        item("Journey").assertIsSelected()
        rule.onNodeWithText(JOURNEY_TEXT).assertIsDisplayed()
        rule.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        item("Weather").assertIsFocused()
        rule.onRoot().performKeyInput { pressKey(Key.Tab) }
        item("Journey").assertIsFocused()
    }
}

/**
 * The shell with a stand-in Weather screen: the real dashboard needs its Hilt view model, which these JVM tests (plain
 * `Application`, no Hilt graph) do not have. The dashboard itself is tested in :feature:weather.
 */
private val shellEntries: (NavKey) -> NavEntry<NavKey> =
    entryProvider {
        entry<WeatherKey> { WeatherStandIn() }
        entry<JourneyKey> { JourneyStandIn() }
    }

@Composable
private fun JourneyStandIn() {
    Text(JOURNEY_TEXT)
}

@Composable
private fun WeatherStandIn() {
    Column {
        Text("Weather", modifier = Modifier.semantics { heading() })
        Text(WEATHER_TEXT)
    }
}

/** Screens that show a saveable click counter, to observe which state survives. */
private val countingEntries: (NavKey) -> NavEntry<NavKey> =
    entryProvider {
        entry<WeatherKey> { Counter("weather") }
        entry<JourneyKey> { Counter("journey") }
        entry<DetailKey> { Counter("detail") }
    }

@Composable
private fun Counter(name: String) {
    var clicks by rememberSaveable { mutableIntStateOf(0) }
    TextButton(onClick = { clicks++ }) { Text("$name $clicks") }
}
