package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** "Clear cached forecasts" in Settings (W-018): the cleared forecast is never shown again. */
@OptIn(ExperimentalCoroutinesApi::class)
class WeatherDashboardClearedCacheTest {
    @get:Rule
    val main = MainDispatcherRule()

    private var cancelledRefreshes = 0
    private val harness =
        DashboardHarness(main.dispatcher) {
            try {
                CompletableDeferred<DomainResult<Forecast, WeatherError>>().await()
            } catch (cancellation: CancellationException) {
                cancelledRefreshes++
                throw cancellation
            }
        }

    private fun show() = harness.fake.emitSnapshot(snapshot(forecast()))

    /** What the real repository reports once the cache is empty and it fetches again. */
    private fun emptyAndFetching() = harness.fake.emitSnapshot(emptySnapshot(isRefreshing = true))

    @Test
    fun `a hidden dashboard drops the cleared forecast at once and reads again only when shown`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            val screen = observe(viewModel)
            show()
            runCurrent()
            assertTrue(viewModel.uiState.value is WeatherUiState.Content)
            screen.cancelAndJoin()
            advanceTimeBy(60_000)

            harness.storage.clear()
            emptyAndFetching()
            runCurrent()

            // What a returning screen renders first.
            assertEquals(WeatherUiState.Loading(Zagreb.toUi()), viewModel.uiState.value)
            assertEquals(0, harness.repository.observers)

            observe(viewModel)
            assertEquals(1, harness.repository.observers)
            assertEquals(WeatherUiState.Loading(Zagreb.toUi()), viewModel.uiState.value)
        }

    @Test
    fun `a clear just after leaving does not wait for the grace period`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            val screen = observe(viewModel)
            show()
            runCurrent()
            screen.cancelAndJoin()
            advanceTimeBy(1_000)
            assertEquals(1, harness.repository.observers)

            harness.storage.clear()
            runCurrent()

            assertEquals(WeatherUiState.Loading(Zagreb.toUi()), viewModel.uiState.value)
            assertEquals(0, harness.repository.observers)
        }

    @Test
    fun `a visible dashboard goes to loading and observes anew`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            show()
            runCurrent()

            emptyAndFetching()
            harness.storage.clear()
            runCurrent()

            assertEquals(WeatherUiState.Loading(Zagreb.toUi()), viewModel.uiState.value)
            assertEquals(1, harness.repository.observers)
        }

    @Test
    fun `a refresh running during the clear is dropped and a new one can start`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            show()
            runCurrent()
            viewModel.refresh()
            runCurrent()

            emptyAndFetching()
            harness.storage.clear()
            runCurrent()
            assertEquals(1, cancelledRefreshes)

            viewModel.refresh()
            runCurrent()
            assertEquals(2, harness.fake.refreshCalls.size)
        }

    @Test
    fun `a view model created after a clear behaves as usual`() =
        runTest(main.dispatcher) {
            harness.storage.clear()
            val viewModel = harness.viewModel()
            observe(viewModel)
            show()
            runCurrent()

            assertTrue(viewModel.uiState.value is WeatherUiState.Content)
        }
}
