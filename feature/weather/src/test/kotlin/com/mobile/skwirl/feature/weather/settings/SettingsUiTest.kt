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

private val Ready = SettingsUiState(DiagnosticsSetting.Choice(false))

/** Settings rows, the Data sources page and their semantics (docs/ACCESSIBILITY.md; V-013). */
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
            retryDiagnostics = { events += "retry" },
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
    fun settingsHasOnlyLanguageAndAbout() {
        setContent()

        val headings = rule.onAllNodes(isHeading()).fetchSemanticsNodes().map { it.config[SemanticsProperties.Text].joinToString() }
        assertEquals(listOf("Settings", "Language", "About"), headings)
        for (text in listOf("Data sources", "Crash and performance reports", "Version 9.8")) {
            row(text).performScrollTo().assertIsDisplayed()
        }
        for (gone in listOf("Clear recent searches", "Clear cached forecasts", "What providers receive", "Open-source licences")) {
            rule.onAllNodes(hasText(gone, substring = true)).assertCountEquals(0)
        }
    }

    @Test
    fun dataSourcesOpensItsOwnPageAndBackReturns() {
        setContent()

        row("Data sources").assert(role(Role.Button)).performScrollTo().performClick()
        rule.onNode(hasText("Data sources") and isHeading()).assertIsDisplayed()
        for (heading in listOf("Credits and licences", "What providers receive")) {
            rule.onNode(hasText(heading) and isHeading()).performScrollTo().assertIsDisplayed()
        }
        val rows =
            listOf(
                "Weather: Open-Meteo.com",
                "Place search: GeoNames",
                "Map: OpenFreeMap",
                "Routes: Mapbox or OSRM",
                "Bridges and tunnels: Valhalla",
                "Names for your location",
                "Fonts: Inter and Fraunces",
                "Open-Meteo forecast",
                "Journey routes",
                "Google Firebase",
                "Kept on this device",
            )
        for (text in rows) row(text).performScrollTo().assertIsDisplayed()
        rule.onAllNodes(hasText("Language")).assertCountEquals(0)

        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNode(hasText("Language") and isHeading()).assertIsDisplayed()
        rule.onNode(hasText("Settings") and isHeading()).assertIsDisplayed()
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun withoutTelemetryThereIsNoSwitchAndFirebaseIsNotListed() {
        setContent(Ready.copy(diagnostics = DiagnosticsSetting.Unavailable))

        rule.onAllNodes(isToggleable()).assertCountEquals(0)
        rule.onAllNodes(hasText("Crash and performance reports")).assertCountEquals(0)
        row("Data sources").performScrollTo().performClick()
        rule.onNode(hasText("Kept on this device")).performScrollTo().assertIsDisplayed()
        rule.onAllNodes(hasText("Google Firebase")).assertCountEquals(0)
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
    fun aFailedSaveShowsInlineWithALabelledRetry() {
        setContent(Ready.copy(diagnosticsFailed = true))

        rule.onNodeWithText("Couldn’t save your choice.").assertExists()
        rule
            .onNodeWithContentDescription("Retry saving your choice")
            .performScrollTo()
            .assertHasClickAction()
            .assert(role(Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)

        rule.onAllNodesWithText("Retry").assertCountEquals(0)
        assertEquals(listOf("retry"), events)
    }

    @Test
    fun linksShowTheirAddressAndAreLabelledButtons() {
        setContent()
        row("Data sources").performScrollTo().performClick()
        val links =
            mapOf(
                "Open-Meteo website" to OPEN_METEO_URL,
                "CC BY 4.0 licence" to CC_BY_URL,
                "GeoNames website" to GEONAMES_URL,
                "OpenStreetMap copyright and licence" to OSM_COPYRIGHT_URL,
                "Mapbox attribution" to MAPBOX_ATTRIBUTION_URL,
                "Fix the map" to FIX_THE_MAP_URL,
                "SIL Open Font License" to OFL_URL,
            )

        for ((name, url) in links) {
            rule
                .onNodeWithContentDescription("$name, $url")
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
        setContent(Ready.copy(diagnosticsFailed = true))

        assertTouchTarget(isToggleable())
        assertTouchTarget(hasText("Data sources"))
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
