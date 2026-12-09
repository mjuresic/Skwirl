package com.mobile.skwirl.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.uiautomator.UiObject2
import org.junit.Rule
import org.junit.Test

class DashboardScrollBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun withoutBaselineProfile() = measureScroll(CompilationMode.None())

    @Test
    fun withBaselineProfile() = measureScroll(CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require))

    private fun measureScroll(compilation: CompilationMode) {
        val journeys = BenchmarkJourneys()
        journeys.seedFixtures()
        lateinit var scrollTarget: UiObject2
        benchmarkRule.measureRepeated(
            packageName = APP_ID,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilation,
            iterations = ITERATIONS,
            setupBlock = {
                journeys.forceStop()
                launchForecast(journeys)
                scrollTarget = journeys.forecastScrollTarget()
            },
        ) {
            journeys.swipeForecast(scrollTarget)
        }
    }
}
