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
private const val BENCHMARK_LOCALE = "en-US"

// One cohesive UI Automator script per journey step; splitting it would scatter the shared selectors.
@Suppress("TooManyFunctions")
internal class BenchmarkJourneys(
    private val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()),
) {
    fun seedFixtures() {
        forceStop()
        // The selectors below read English labels: pin the benchmark app's language so a Croatian device measures too.
        device.executeShellCommand("cmd locale set-app-locales $APP_ID --locales $BENCHMARK_LOCALE")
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

    fun forecastScrollTarget(): UiObject2 = find(By.res("dashboardScroll"))

    fun swipeForecast(scroll: UiObject2) {
        scroll.swipe(Direction.UP, SCROLL_DISTANCE)
        device.waitForIdle()
    }

    fun scrollToDailyForecast() {
        val scroll = forecastScrollTarget()
        val dailyHeading = By.text("7 days").pkg(APP_ID)
        swipeForecast(scroll)
        check(device.hasObject(dailyHeading) || scroll.scrollUntil(Direction.DOWN, Until.findObject(dailyHeading)) != null) {
            "Could not scroll to the daily forecast"
        }
    }

    fun returnToTop() {
        forecastScrollTarget().scrollUntil(Direction.UP, Until.findObject(By.descStartsWith("Forecast:")))
    }

    fun openPlaceSelector(
        from: String = START_CITY,
        city: String = SECOND_CITY,
    ): UiObject2 {
        find(By.desc("$from, change place")).click()
        val selector = savedPlaceSelector(city)
        // The selector is already package-scoped; find() would add a second package filter and throw.
        checkNotNull(device.wait(Until.findObject(selector), SELECTOR_TIMEOUT_MS)) { "Timed out waiting for $selector" }
        device.waitForIdle()
        return checkNotNull(device.findObjects(selector).singleOrNull()) {
            "Expected one saved-place row for the benchmark fixture city $city"
        }
    }

    fun selectPlace(
        destination: UiObject2,
        city: String = SECOND_CITY,
    ) {
        destination.click()
        check(device.wait(Until.gone(savedPlaceSelector(city)), SELECTOR_TIMEOUT_MS)) {
            "Saved-places sheet stayed open after selection"
        }
        awaitForecast(city)
    }

    private fun savedPlaceSelector(city: String): BySelector = By.res("benchmarkSavedPlace:$city").pkg(APP_ID).clickable(true)

    fun visitSettings() {
        find(By.desc("More options")).click()
        find(By.res("benchmarkSettingsMenuItem")).click()
        find(By.text("Language"))
        find(By.desc("Back")).click()
        awaitForecast(SECOND_CITY)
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
