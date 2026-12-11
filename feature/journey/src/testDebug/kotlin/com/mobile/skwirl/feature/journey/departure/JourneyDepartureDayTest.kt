package com.mobile.skwirl.feature.journey.departure

import androidx.compose.ui.test.junit4.createComposeRule
import com.mobile.skwirl.feature.journey.route.rememberRouteFormat
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Smart Departure can suggest tomorrow morning; the day must be said, not left to the clock (V-009). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-rUS")
class JourneyDepartureDayTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun dayIsNamedOnlyWhenItIsNotToday() {
        val zone = ZoneId.of("Europe/Zagreb")
        val today = LocalDate.of(2026, 12, 10)
        val labels = mutableListOf<String?>()
        compose.setContent {
            val format = rememberRouteFormat()
            labels +=
                listOf(
                    departureDay(ZonedDateTime.of(2026, 12, 10, 18, 0, 0, 0, zone), today, format),
                    departureDay(ZonedDateTime.of(2026, 12, 11, 6, 13, 0, 0, zone), today, format),
                    departureDay(ZonedDateTime.of(2026, 12, 12, 6, 13, 0, 0, zone), today, format),
                )
        }
        compose.waitForIdle()
        assertEquals(listOf(null, "Tomorrow", "Sat, Dec 12"), labels.take(3))
    }
}
