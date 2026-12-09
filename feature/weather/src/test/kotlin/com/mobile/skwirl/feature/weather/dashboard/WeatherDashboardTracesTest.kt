package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherDashboardTracesTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `initial load from warm cache records source cache and stops once without resubscribe duplicates`() =
        runTest(main.dispatcher) {
            val harness = DashboardHarness(main.dispatcher)
            // Seed snapshot before observing to simulate a warm cache hit on initial load.
            harness.fake.emitSnapshot(snapshot(forecast(place = Zagreb)))

            val viewModel = harness.viewModel()
            val screen = observe(viewModel)

            assertTrue(viewModel.uiState.value is WeatherUiState.Content)
            assertTrue(harness.traces.openTraces.isEmpty())
            assertEquals(1, harness.traces.dashboardTraces.size)
            val trace = harness.traces.dashboardTraces.single()
            assertEquals("weather_dashboard_load", trace.name)
            assertEquals(1, trace.stopCount)
            assertEquals(
                mapOf("source" to "cache", "cache_hit" to "true", "outcome" to "success"),
                trace.attributes,
            )

            // Unsubscribing past the 5s timeout and re-collecting retained content must not emit a duplicate load trace.
            screen.cancel()
            pass(harness, Duration.ofSeconds(6))
            val rescreen = observe(viewModel)
            assertEquals(1, harness.traces.dashboardTraces.size)
            assertTrue(harness.traces.openTraces.isEmpty())
            rescreen.cancel()
        }

    @Test
    fun `initial load from network after cache miss records source network and stops once`() =
        runTest(main.dispatcher) {
            val harness = DashboardHarness(main.dispatcher)
            val viewModel = harness.viewModel()
            observe(viewModel)

            // While still loading, one trace is open.
            assertEquals(1, harness.traces.dashboardTraces.size)
            assertEquals(1, harness.traces.openTraces.size)

            harness.fake.emitSnapshot(snapshot(forecast(place = Zagreb)))
            runCurrent()

            assertTrue(harness.traces.openTraces.isEmpty())
            val trace = harness.traces.dashboardTraces.single()
            assertEquals(1, trace.stopCount)
            assertEquals(
                mapOf("source" to "network", "cache_hit" to "false", "outcome" to "success"),
                trace.attributes,
            )
        }

    @Test
    fun `initial load failure and subsequent retry record typed error outcomes and matched stops`() =
        runTest(main.dispatcher) {
            var refreshGate = CompletableDeferred<DomainResult<Forecast, WeatherError>>()
            val harness = DashboardHarness(main.dispatcher) { refreshGate.await() }
            val viewModel = harness.viewModel()
            observe(viewModel)

            harness.fake.emitSnapshot(emptySnapshot(lastError = WeatherError.Network(NetworkFailureKind.OFFLINE)))
            runCurrent()

            assertTrue(harness.traces.openTraces.isEmpty())
            assertEquals(1, harness.traces.dashboardTraces.size)
            assertEquals(
                mapOf("source" to "network", "cache_hit" to "false", "outcome" to "offline"),
                harness.traces.dashboardTraces[0].attributes,
            )
            assertEquals(1, harness.traces.dashboardTraces[0].stopCount)

            // User taps Retry -> fails with RateLimited -> stops with outcome=rate_limited.
            viewModel.retry()
            runCurrent()
            assertEquals(1, harness.traces.openTraces.size)
            refreshGate.complete(DomainResult.Failure(WeatherError.RateLimited(Duration.ofSeconds(30))))
            runCurrent()

            assertTrue(harness.traces.openTraces.isEmpty())
            assertEquals(2, harness.traces.dashboardTraces.size)
            assertEquals(
                mapOf("source" to "network", "cache_hit" to "false", "outcome" to "rate_limited"),
                harness.traces.dashboardTraces[1].attributes,
            )
            assertEquals(1, harness.traces.dashboardTraces[1].stopCount)

            // Next retry succeeds -> stops with outcome=success.
            refreshGate = CompletableDeferred()
            viewModel.retry()
            runCurrent()
            val refreshed = forecast(place = Zagreb)
            refreshGate.complete(DomainResult.Success(refreshed))
            harness.fake.emitSnapshot(snapshot(refreshed))
            runCurrent()

            assertTrue(harness.traces.openTraces.isEmpty())
            assertEquals(3, harness.traces.dashboardTraces.size)
            assertEquals(
                mapOf("source" to "network", "cache_hit" to "false", "outcome" to "success"),
                harness.traces.dashboardTraces[2].attributes,
            )
            assertEquals(1, harness.traces.dashboardTraces[2].stopCount)
        }

    @Test
    fun `initial load and in-flight refresh superseded by newer place selection close with cancelled and rethrow cancellation`() =
        runTest(main.dispatcher) {
            val refreshGate = CompletableDeferred<DomainResult<Forecast, WeatherError>>()
            var refreshCancellationCount = 0
            val harness =
                DashboardHarness(main.dispatcher) {
                    try {
                        refreshGate.await()
                    } catch (cancellation: CancellationException) {
                        refreshCancellationCount++
                        throw cancellation
                    }
                }
            val viewModel = harness.viewModel()
            observe(viewModel)

            // 1. Initial load of Zagreb is superseded before completing by selecting Kathmandu.
            assertEquals(1, harness.traces.openTraces.size)
            viewModel.selectPlace(Kathmandu)
            runCurrent()

            // Trace 0 (Zagreb initial load) closed as cancelled; Trace 1 (Kathmandu initial load) is now active.
            assertEquals(2, harness.traces.dashboardTraces.size)
            assertEquals(1, harness.traces.dashboardTraces[0].stopCount)
            assertEquals(mapOf("outcome" to "cancelled"), harness.traces.dashboardTraces[0].attributes)
            assertEquals(1, harness.traces.openTraces.size)

            // Settle Kathmandu initial load.
            harness.fake.emitSnapshot(snapshot(forecast(place = Kathmandu)))
            runCurrent()
            assertTrue(harness.traces.openTraces.isEmpty())
            assertEquals(1, harness.traces.dashboardTraces[1].stopCount)
            assertEquals(
                mapOf("source" to "network", "cache_hit" to "false", "outcome" to "success"),
                harness.traces.dashboardTraces[1].attributes,
            )

            // 2. Start an explicit refresh on Kathmandu, then supersede it by selecting Zagreb.
            viewModel.refresh()
            runCurrent()
            assertEquals(3, harness.traces.dashboardTraces.size)
            assertEquals(1, harness.traces.openTraces.size)

            viewModel.selectPlace(Zagreb)
            runCurrent()

            // Refresh coroutine saw real CancellationException (never swallowed) and Trace 2 stopped with cancelled.
            assertEquals(1, refreshCancellationCount)
            assertEquals(1, harness.traces.dashboardTraces[2].stopCount)
            assertEquals(mapOf("outcome" to "cancelled"), harness.traces.dashboardTraces[2].attributes)

            // Settle Zagreb load and verify zero open traces remain and every trace stopped exactly once.
            harness.fake.emitSnapshot(snapshot(forecast(place = Zagreb)))
            runCurrent()
            assertTrue(harness.traces.openTraces.isEmpty())
            assertEquals(4, harness.traces.dashboardTraces.size)
            harness.traces.dashboardTraces.forEach { trace ->
                assertEquals("Every dashboard trace must stop exactly once", 1, trace.stopCount)
                trace.attributes.values.forEach { value ->
                    assertTrue("Place name leaked into attribute: $value", !value.contains("Zagreb") && !value.contains("Kathmandu"))
                }
            }
        }
}
