package com.mobile.skwirl.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class StartupBenchmark(
    private val startupMode: StartupMode,
    private val withBaselineProfile: Boolean,
) {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun startup() {
        val journeys = BenchmarkJourneys()
        journeys.seedFixtures()
        benchmarkRule.measureRepeated(
            packageName = APP_ID,
            metrics = listOf(StartupTimingMetric()),
            compilationMode =
                if (withBaselineProfile) {
                    CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require)
                } else {
                    CompilationMode.None()
                },
            startupMode = startupMode,
            iterations = ITERATIONS,
            setupBlock = { pressHome() },
        ) {
            // Wait for the seeded dashboard, whose Content state triggers ReportDrawn.
            launchForecast(journeys)
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}, baselineProfile={1}")
        fun cases(): List<Array<Any>> = StartupMode.entries.flatMap { mode -> listOf(arrayOf(mode, false), arrayOf(mode, true)) }
    }
}
