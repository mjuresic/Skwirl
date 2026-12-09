package com.mobile.skwirl.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import org.junit.Rule
import org.junit.Test

class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    private val journeys = BenchmarkJourneys()

    @Test
    fun startup() {
        journeys.seedFixtures()
        baselineProfileRule.collect(
            packageName = APP_ID,
            includeInStartupProfile = true,
        ) {
            pressHome()
            launchForecast(journeys)
        }
    }

    @Test
    fun weatherJourneys() {
        journeys.seedFixtures()
        baselineProfileRule.collect(packageName = APP_ID) {
            pressHome()
            launchForecast(journeys)
            journeys.scrollForecast()
            journeys.returnToTop()
            journeys.searchAndSelect()
            journeys.openSavedPlacesAndSettings()
            // Collection can repeat the block until the profile stabilizes.
            journeys.searchAndSelect(from = SECOND_CITY, city = START_CITY)
        }
    }
}
