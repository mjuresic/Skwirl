package com.mobile.skwirl.feature.weather.settings

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.LocaleList
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private val Ready =
    SettingsUiState(DiagnosticsSetting.Choice(false), hasRecentSearches = true, hasForecasts = true)

/** Settings rows, dialogs and their semantics (docs/ACCESSIBILITY.md). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-rUS")
class SettingsUiTest {
    @get:Rule
    val rule = createComposeRule()

    private var state by mutableStateOf(Ready)
    private var applicationLocales by mutableStateOf(LocaleList.getEmptyLocaleList())
    private val events = mutableListOf<String>()
    private val actions =
        SettingsActions(
            back = { events += "back" },
            setDiagnostics = { events += "diagnostics $it" },
            clearRecents = { events += "clear recents" },
            clearForecasts = { events += "clear forecasts" },
            retry = { events += "retry $it" },
            openLink = { events += "open $it" },
            setLanguage = { applicationLocales = it },
        )

    private fun setContent(initial: SettingsUiState = Ready) {
        state = initial
        rule.setContent {
            SkwirlTheme(darkTheme = false, reduceMotion = true) {
                Settings(state, actions, versionName = "9.8", applicationLocales = applicationLocales)
            }
        }
    }

    private fun role(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    private fun row(title: String) = rule.onNode(hasText(title))

    private fun assertTouchTarget(matcher: SemanticsMatcher) {
        val node = rule.onNode(matcher).performScrollTo().fetchSemanticsNode()
        with(node.layoutInfo.density) {
            assertTrue("${node.config}", node.touchBoundsInRoot.height.toDp() >= 48.dp)
            assertTrue("${node.config}", node.touchBoundsInRoot.width.toDp() >= 48.dp)
        }
    }

    @Test
    fun everySectionIsAHeadingAndEveryRowIsThere() {
        setContent()

        rule.onNode(hasText("Settings") and isHeading()).assertIsDisplayed()
        for (heading in listOf("Language", "Privacy", "What providers receive", "Data sources", "About")) {
            rule.onNode(hasText(heading) and isHeading()).performScrollTo().assertIsDisplayed()
        }
        val texts =
            listOf(
                "Crash and performance reports",
                "Clear recent searches",
                "Clear cached forecasts",
                "Open-Meteo forecast",
                "Open-Meteo time zone lookup",
                "Open-Meteo place search",
                "Your device’s place name service",
                "Google Firebase",
                "Kept on this device",
                "Weather: Open-Meteo.com",
                "Place search: GeoNames",
                "Names for your location",
                "Open-source licences",
                "Version 9.8",
            )
        for (text in texts) row(text).performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "hr-rHR")
    fun languageRowsAnnounceTheChoiceAndPassPlatformLocaleLists() {
        setContent()
        val croatian = row("Hrvatski").assert(role(Role.RadioButton)).assertHasClickAction()
        val english = row("English").assert(role(Role.RadioButton)).assertHasClickAction()
        val system = row("Jezik sustava").assert(role(Role.RadioButton)).assertHasClickAction()
        val selected = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Odabrano")
        val notSelected = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Nije odabrano")

        rule.onNode(hasText("Jezik") and isHeading()).assertIsDisplayed()
        system.assertIsSelected().assert(selected)
        croatian
            .assertIsNotSelected()
            .assert(notSelected)
            .performScrollTo()
            .performClick()
        rule.runOnIdle { assertEquals(LocaleList.forLanguageTags("hr"), applicationLocales) }
        croatian.assertIsSelected().assert(selected)
        english
            .assertIsNotSelected()
            .assert(notSelected)
            .performScrollTo()
            .performClick()
        rule.runOnIdle { assertEquals(LocaleList.forLanguageTags("en"), applicationLocales) }
        english.assertIsSelected().assert(selected)
        system
            .assertIsNotSelected()
            .assert(notSelected)
            .performScrollTo()
            .performClick()
        rule.runOnIdle { assertEquals(LocaleList.getEmptyLocaleList(), applicationLocales) }
        system.assertIsSelected().assert(selected)
    }

    @Test
    fun theReportsRowIsOneSwitchWithItsState() {
        setContent()

        rule.onAllNodes(isToggleable()).assertCountEquals(1)
        val switch = rule.onNode(isToggleable())
        switch.assert(role(Role.Switch)).assertIsOff().assertIsEnabled()
        switch.assert(hasText("Crash and performance reports"))
        switch.assert(hasText("Firebase Crashlytics", substring = true))
        switch.assert(hasText("Firebase Performance Monitoring", substring = true))
        assertTouchTarget(isToggleable())

        switch.performScrollTo().performClick()
        assertEquals(listOf("diagnostics true"), events)
        state = Ready.copy(diagnostics = DiagnosticsSetting.Choice(true))
        switch.assertIsOn().performClick()
        assertEquals("diagnostics false", events.last())
    }

    @Test
    fun theSwitchIsDisabledUntilTheChoiceIsRead() {
        setContent(Ready.copy(diagnostics = DiagnosticsSetting.Loading))

        rule.onNode(isToggleable()).assertIsNotEnabled()
    }

    @Test
    fun aBuildWithoutTelemetrySaysSoAndHasNoSwitch() {
        setContent(Ready.copy(diagnostics = DiagnosticsSetting.Unavailable))

        rule.onAllNodes(isToggleable()).assertCountEquals(0)
        row("Crash and performance reports").assert(hasText("Not available in this build."))
    }

    @Test
    fun clearingAsksFirstAndCancelDoesNothing() {
        setContent()

        row("Clear recent searches").assert(role(Role.Button)).performScrollTo().performClick()
        rule.onNode(isDialog()).assertIsDisplayed()
        rule.onNodeWithText("Clear recent searches?").assertIsDisplayed()
        rule.onNodeWithText("Cancel").performClick()

        rule.onAllNodes(isDialog()).assertCountEquals(0)
        assertEquals(emptyList<String>(), events)

        row("Clear recent searches").performScrollTo().performClick()
        rule.onNodeWithText("Clear").performClick()
        rule.onAllNodes(isDialog()).assertCountEquals(0)
        assertEquals(listOf("clear recents"), events)
    }

    @Test
    fun clearingForecastsSaysSavedPlacesAreKept() {
        setContent()

        row("Clear cached forecasts").performScrollTo().performClick()
        rule.onNode(hasText("Forecasts stored on this device are removed.", substring = true)).assertIsDisplayed()
        rule.onNodeWithText("Clear").performClick()

        assertEquals(listOf("clear forecasts"), events)
    }

    @Test
    fun withNothingToClearTheRowsSaySoAndAreDisabled() {
        setContent(Ready.copy(hasRecentSearches = false, hasForecasts = false))

        row("Clear recent searches").assert(hasText("No recent searches")).assertIsNotEnabled()
        row("Clear cached forecasts").assert(hasText("No cached forecasts")).assertIsNotEnabled()
    }

    @Test
    fun failuresShowInlineWithALabelledRetry() {
        setContent(Ready.copy(failed = SettingsAction.entries.toSet()))

        rule.onNodeWithText("Couldn’t save your choice.").assertExists()
        rule.onNodeWithText("Couldn’t clear recent searches.").assertExists()
        rule.onNodeWithText("Couldn’t clear the cache.").assertExists()
        listOf("Retry saving your choice", "Retry clearing recent searches", "Retry clearing the cache").forEach { label ->
            rule
                .onNodeWithContentDescription(label)
                .performScrollTo()
                .assertHasClickAction()
                .assert(role(Role.Button))
                .performSemanticsAction(SemanticsActions.OnClick)
        }

        rule.onAllNodesWithText("Retry").assertCountEquals(0)
        assertEquals(SettingsAction.entries.map { "retry $it" }, events)
    }

    @Test
    fun linksShowTheirAddressAndAreLabelledButtons() {
        setContent()
        val links =
            mapOf(
                "Open-Meteo website, https://open-meteo.com/" to "https://open-meteo.com/",
                "CC BY 4.0 licence, https://creativecommons.org/licenses/by/4.0/" to "https://creativecommons.org/licenses/by/4.0/",
                "GeoNames website, https://www.geonames.org/" to "https://www.geonames.org/",
            )

        for ((label, url) in links) {
            rule
                .onNodeWithContentDescription(label)
                .performScrollTo()
                .assert(role(Role.Button))
                .assertHasClickAction()
                .performClick()
            assertEquals("open $url", events.last())
            // The address is on screen as text, not only behind the tap.
            rule.onAllNodesWithText("$url ↗", useUnmergedTree = true).assertCountEquals(1)
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h800dp-xhdpi", fontScale = 2f)
    fun atTwiceTheFontSizeEveryControlStaysReachableAndLargeEnough() {
        setContent(Ready.copy(failed = SettingsAction.entries.toSet()))

        assertTouchTarget(isToggleable())
        assertTouchTarget(hasText("Clear recent searches"))
        assertTouchTarget(hasText("Clear cached forecasts"))
        rule.onNodeWithContentDescription("Back").assertIsDisplayed()
        rule.onNodeWithText("Version 9.8").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun backCloses() {
        setContent()

        rule.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf("back"), events)
    }

    @Test
    fun openingALinkStartsABrowserAndReportsWhenThereIsNone() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val app = shadowOf(ApplicationProvider.getApplicationContext<Application>())

        app.checkActivities(true)
        assertEquals(false, activity.openInBrowser(OPEN_METEO_URL))

        app.checkActivities(false)
        assertEquals(true, activity.openInBrowser(OPEN_METEO_URL))
        val started = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals(OPEN_METEO_URL, started.dataString)
    }
}
