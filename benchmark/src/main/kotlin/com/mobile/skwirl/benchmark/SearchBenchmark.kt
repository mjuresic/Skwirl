package com.mobile.skwirl.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import org.junit.Rule
import org.junit.Test

class SearchBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun withoutBaselineProfile() = measureSearch(CompilationMode.None())

    @Test
    fun withBaselineProfile() = measureSearch(CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require))

    private fun measureSearch(compilation: CompilationMode) {
        val journeys = BenchmarkJourneys()
        journeys.seedFixtures()
        benchmarkRule.measureRepeated(
            packageName = APP_ID,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilation,
            iterations = ITERATIONS,
            setupBlock = {
                journeys.seedFixtures()
                launchForecast(journeys)
            },
        ) {
            journeys.searchAndSelect()
        }
    }
}
