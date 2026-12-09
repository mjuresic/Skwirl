package com.mobile.skwirl

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mobile.skwirl.core.data.cache.ForecastCache
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.privacy.TelemetryConsent
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.WeatherSource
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
import java.time.Clock
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

private const val TIMEOUT_MS = 10_000L

/** Settings through the real app graph: reached from the app bar, and its clear actions change the real storage. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class SettingsFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject
    lateinit var library: PlaceLibrary

    @Inject
    lateinit var cache: ForecastCache

    @Inject
    lateinit var consent: TelemetryConsent

    @Inject
    lateinit var clock: Clock

    private val place = Place("Split", ZoneId.of("Europe/Zagreb"), Coordinates.of(43.508, 16.440))

    /** A fresh cached forecast, so the dashboard does not need the network. */
    private suspend fun seedForecast() {
        val now = clock.instant()
        val hour = HourlyForecast(now.truncatedTo(ChronoUnit.HOURS), Celsius(18.0), null, null, null, null, null, null, null, null)
        cache.replace(
            place,
            Forecast(
                place = place,
                source = WeatherSource.OpenMeteo,
                retrievedAt = now,
                currentExpiresAt = now.plusSeconds(900),
                forecastExpiresAt = now.plusSeconds(3600),
                hourly = listOf(hour),
            ),
        )
    }

    private fun waitFor(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun clear(row: String) {
        waitFor(hasText(row) and isEnabled())
        compose.onNode(hasText(row) and isEnabled()).performScrollTo().performClick()
        compose.onNodeWithText("Clear").performClick()
        waitFor(hasText(row) and isNotEnabled())
    }

    @Test
    fun clearingFromSettingsEmptiesHistoryAndCacheButKeepsSavedPlaces() {
        hilt.inject()
        runBlocking {
            seedForecast()
            library.setSaved(place, true)
            library.choose(place)
        }
        // The device may already hold saved places; clearing must leave all of them as they are.
        val savedBefore = runBlocking { library.saved.first() }
        assertTrue(place in savedBefore)
        val selector = hasContentDescription("Split, change place")
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor(selector)
            compose.onNode(hasContentDescription("More options")).performClick()
            compose.onNodeWithText("Settings").performClick()
            waitFor(hasText("Privacy"))
            assertEquals(BuildConfig.FIREBASE_CONFIGURED, consent.isAvailable)
            if (!BuildConfig.FIREBASE_CONFIGURED) waitFor(hasText("Not available in this build."))

            clear("Clear recent searches")
            clear("Clear cached forecasts")

            runBlocking {
                assertTrue(library.recent.first().isEmpty())
                assertEquals(0, cache.cachedPlaceCount())
                assertEquals(savedBefore, library.saved.first())
                assertEquals(place, library.selected.first())
                assertFalse(consent.enabled.first())
            }
            compose.onNode(hasContentDescription("Back")).performClick()
            waitFor(selector)
            runBlocking { library.setSaved(place, false) }
        }
    }
}
