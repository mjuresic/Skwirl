package com.mobile.skwirl

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mobile.skwirl.core.domain.privacy.TelemetryConsent
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import javax.inject.Inject

private const val TIMEOUT_MS = 10_000L

/** Settings through the real app graph: reached from Weather's app bar and from Journey (V-013). */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class SettingsFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject
    lateinit var consent: TelemetryConsent

    // A locale change recreates the activity on its own schedule. While the old activity is gone and the new one has not
    // called setContent yet, Compose reports "No compose hierarchies found" instead of an empty result: keep waiting.
    private fun waitFor(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        compose.waitUntil(TIMEOUT_MS) {
            try {
                compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
            } catch (_: IllegalStateException) {
                false
            }
        }

    @Test
    fun languageChangeRestoresSettingsAndPersistsUntilSystemDefaultIsSelected() {
        hilt.inject()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(LocaleManager::class.java)
        val original = manager.applicationLocales
        try {
            manager.applicationLocales = LocaleList.forLanguageTags("en")
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                compose.onNode(hasContentDescription("More options")).performClick()
                compose.onNodeWithText("Settings").performClick()
                waitFor(hasText("Language"))

                compose.onNodeWithText("Hrvatski").performScrollTo().performClick()
                waitFor(hasText("Jezik"))
                compose.onNodeWithText("Hrvatski").assertIsSelected()
                assertEquals(LocaleList.forLanguageTags("hr"), manager.applicationLocales)

                scenario.recreate()
                waitFor(hasText("Jezik"))
                compose.onNodeWithText("Hrvatski").assertIsSelected()

                manager.applicationLocales = LocaleList.forLanguageTags("en")
                waitFor(hasText("Language"))
                compose.onNodeWithText("English").assertIsSelected()

                compose.onNodeWithText("System default").performScrollTo().performClick()
                assertEquals(LocaleList.getEmptyLocaleList(), manager.applicationLocales)
            }
        } finally {
            manager.applicationLocales = original
        }
    }

    /** V-013: Settings opens from Journey too, holds Language and About, and Data sources is a page of its own. */
    @Test
    fun settingsFromJourneyOpensDataSourcesAndBackReturnsToJourney() {
        hilt.inject()
        ActivityScenario.launch(MainActivity::class.java).use {
            val journeyTab = hasText("Journey") and hasClickAction()
            waitFor(journeyTab)
            compose.onNode(journeyTab).performClick()
            val settings = hasContentDescription("Settings") and hasClickAction()
            waitFor(settings)
            compose.onNode(settings).performClick()
            waitFor(hasText("Language"))
            assertEquals(BuildConfig.FIREBASE_CONFIGURED, consent.isAvailable)
            if (!BuildConfig.FIREBASE_CONFIGURED) {
                assertTrue(compose.onAllNodes(hasText("Crash and performance reports")).fetchSemanticsNodes().isEmpty())
            }

            compose.onNodeWithText("Data sources").performScrollTo().performClick()
            waitFor(hasText("Credits and licences"))
            compose.onNode(hasContentDescription("Back")).performClick()
            waitFor(hasText("Language"))
            compose.onNode(hasContentDescription("Back")).performClick()
            waitFor(settings)
            runBlocking { assertFalse(consent.enabled.first()) }
        }
    }
}
