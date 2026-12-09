package com.mobile.skwirl.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

internal const val APP_ID = "com.mobile.skwirl.benchmark"
internal const val ITERATIONS = 10
internal const val START_CITY = "Zagreb"
internal const val SECOND_CITY = "Split"
private const val SELECTOR_TIMEOUT_MS = 8_000L
private const val FIXTURE_TIMEOUT_MS = 30_000L
private const val FIXTURE_STATUS_PREFIX = "Benchmark fixtures "
private const val FIXTURES_READY = "Benchmark fixtures ready"

internal class BenchmarkJourneys(
    private val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()),
) {
    fun seedFixtures() {
        forceStop()
        try {
            val output =
                device.executeShellCommand(
                    "am start -W -n $APP_ID/com.mobile.skwirl.MainActivity --ez skwirl.benchmark.seedFixtures true",
                )
            check("Status: ok" in output) { "Benchmark fixture activity failed to start. $output" }

            val statusSelector = By.textStartsWith(FIXTURE_STATUS_PREFIX).pkg(APP_ID).enabled(true)
            val status =
                checkNotNull(device.wait(Until.findObject(statusSelector), FIXTURE_TIMEOUT_MS)) {
                    "Timed out waiting for benchmark fixture setup. $output"
                }
            val message = status.text
            check(message == FIXTURES_READY) { "Benchmark fixture setup failed. $message" }
            status.click()
            check(device.wait(Until.gone(statusSelector), SELECTOR_TIMEOUT_MS)) { "Benchmark fixture activity stayed open" }
        } finally {
            forceStop()
        }
    }

    fun forceStop() {
        device.executeShellCommand("am force-stop $APP_ID")
    }

    fun awaitForecast(city: String = START_CITY) {
        find(By.desc("$city, change place"))
        find(By.descStartsWith("Forecast: "))
    }

    fun scrollForecast() {
        val scroll = find(By.res("dashboardScroll"))
        val dailyHeading = By.text("7 days").pkg(APP_ID)
        scroll.swipe(Direction.UP, SCROLL_DISTANCE)
        check(device.hasObject(dailyHeading) || scroll.scrollUntil(Direction.DOWN, Until.findObject(dailyHeading)) != null) {
            "Could not scroll to the daily forecast"
        }
    }

    fun returnToTop() {
        find(By.res("dashboardScroll")).scrollUntil(Direction.UP, Until.findObject(By.descStartsWith("Forecast:")))
    }

    fun searchAndSelect(
        from: String = START_CITY,
        city: String = SECOND_CITY,
    ) {
        // The place selector opens the saved-places sheet; both fixture cities are saved, so every pass can switch.
        find(By.desc("$from, change place")).click()
        find(By.desc("Search for a place"))
        find(By.descStartsWith("$city, ").clickable(true)).click()
        awaitForecast(city)
    }

    fun openSavedPlacesAndSettings() {
        openMenuItem("Settings")
        find(By.text("Privacy"))
        find(By.desc("Back")).click()
        awaitForecast(SECOND_CITY)
    }

    private fun openMenuItem(title: String) {
        find(By.desc("More options")).click()
        find(By.text(title)).click()
    }

    private fun find(selector: BySelector): UiObject2 =
        checkNotNull(device.wait(Until.findObject(selector.pkg(APP_ID)), SELECTOR_TIMEOUT_MS)) {
            "Timed out waiting for $selector"
        }

    private companion object {
        const val SCROLL_DISTANCE = 0.6f
    }
}

internal fun MacrobenchmarkScope.launchForecast(journeys: BenchmarkJourneys) {
    startActivityAndWait()
    journeys.awaitForecast()
}
