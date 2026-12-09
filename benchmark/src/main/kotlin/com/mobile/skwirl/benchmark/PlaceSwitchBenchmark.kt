package com.mobile.skwirl.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.uiautomator.UiObject2
import org.junit.Rule
import org.junit.Test

class PlaceSwitchBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun withoutBaselineProfile() = measurePlaceSwitch(CompilationMode.None())

    @Test
    fun withBaselineProfile() = measurePlaceSwitch(CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require))

    private fun measurePlaceSwitch(compilation: CompilationMode) {
        val journeys = BenchmarkJourneys()
        journeys.seedFixtures()
        lateinit var destination: UiObject2
        benchmarkRule.measureRepeated(
            packageName = APP_ID,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilation,
            iterations = ITERATIONS,
            setupBlock = {
                journeys.seedFixtures()
                launchForecast(journeys)
                destination = journeys.openPlaceSelector()
            },
        ) {
            journeys.selectPlace(destination)
        }
    }
}
