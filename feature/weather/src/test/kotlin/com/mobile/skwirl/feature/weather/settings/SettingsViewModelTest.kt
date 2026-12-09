package com.mobile.skwirl.feature.weather.settings

import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import com.mobile.skwirl.core.domain.privacy.TelemetryConsentWriteFailure
import com.mobile.skwirl.core.domain.weather.ForecastClearFailure
import com.mobile.skwirl.feature.weather.dashboard.FakeForecastStorage
import com.mobile.skwirl.feature.weather.dashboard.FakeNetworkMonitor
import com.mobile.skwirl.feature.weather.dashboard.MainDispatcherRule
import com.mobile.skwirl.feature.weather.dashboard.Zagreb
import com.mobile.skwirl.feature.weather.location.FakePlaceLibrary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val consent = FakeTelemetryConsent()
    private val library = FakePlaceLibrary().apply { recent.value = listOf(Zagreb) }
    private val storage = FakeForecastStorage()
    private val store = ViewModelStore()

    private fun TestScope.viewModel(
        telemetry: FakeTelemetryConsent = consent,
        places: PlaceLibrary = library,
    ): SettingsViewModel {
        val viewModel = SettingsViewModel(telemetry, places, storage, FakeNetworkMonitor())
        store.put("settings", viewModel)
        backgroundScope.launch { viewModel.uiState.collect {} }
        runCurrent()
        return viewModel
    }

    private val SettingsViewModel.state get() = uiState.value

    @Test
    fun `reports start off and the switch drives collection through the consent`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            assertEquals(DiagnosticsSetting.Choice(false), viewModel.state.diagnostics)
            assertEquals(emptyList<Boolean>(), consent.collection)

            viewModel.setDiagnosticsEnabled(true)
            runCurrent()
            assertEquals(DiagnosticsSetting.Choice(true), viewModel.state.diagnostics)

            viewModel.setDiagnosticsEnabled(false)
            runCurrent()
            assertEquals(DiagnosticsSetting.Choice(false), viewModel.state.diagnostics)
            assertEquals(listOf(true, false), consent.collection)
        }

    @Test
    fun `a choice that cannot be saved leaves the switch and offers retry`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            consent.failWrites = true

            viewModel.setDiagnosticsEnabled(true)
            runCurrent()
            assertEquals(DiagnosticsSetting.Choice(false), viewModel.state.diagnostics)
            assertEquals(setOf(SettingsAction.DIAGNOSTICS), viewModel.state.failed)

            consent.failWrites = false
            viewModel.retry(SettingsAction.DIAGNOSTICS)
            runCurrent()
            assertEquals(DiagnosticsSetting.Choice(true), viewModel.state.diagnostics)
            assertEquals(emptySet<SettingsAction>(), viewModel.state.failed)
        }

    @Test
    fun `an error from an earlier tap does not outlive a later one that was saved`() =
        runTest(main.dispatcher) {
            val first = CompletableDeferred<Unit>()
            val second = CompletableDeferred<Unit>()
            consent.beforeWrite = { enabled ->
                if (enabled) {
                    first.await()
                    throw TelemetryConsentWriteFailure()
                }
                second.await()
            }
            val viewModel = viewModel()
            viewModel.setDiagnosticsEnabled(true)
            viewModel.setDiagnosticsEnabled(false)
            runCurrent()

            first.complete(Unit)
            runCurrent()
            assertEquals(setOf(SettingsAction.DIAGNOSTICS), viewModel.state.failed)
            second.complete(Unit)
            runCurrent()

            assertEquals(emptySet<SettingsAction>(), viewModel.state.failed)
            assertEquals(DiagnosticsSetting.Choice(false), viewModel.state.diagnostics)
        }

    @Test
    fun `a build without telemetry has no switch`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel(telemetry = FakeTelemetryConsent(isAvailable = false))

            assertEquals(DiagnosticsSetting.Unavailable, viewModel.state.diagnostics)
        }

    @Test
    fun `clearing recent searches empties them, disables the row and confirms once`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            assertEquals(true, viewModel.state.hasRecentSearches)

            viewModel.messages.test {
                viewModel.clearRecentSearches()
                runCurrent()
                assertEquals(SettingsMessage.RECENTS_CLEARED, awaitItem())
                expectNoEvents()
            }
            assertEquals(false, viewModel.state.hasRecentSearches)
            assertEquals(emptyList<Any>(), library.recent.value)
            assertEquals(0, storage.clearRequests)
        }

    @Test
    fun `clearing forecasts clears storage and keeps places`() =
        runTest(main.dispatcher) {
            library.saved.value = listOf(Zagreb)
            val viewModel = viewModel()
            assertEquals(true, viewModel.state.hasForecasts)

            viewModel.messages.test {
                viewModel.clearForecasts()
                runCurrent()
                assertEquals(SettingsMessage.FORECASTS_CLEARED, awaitItem())
            }
            assertEquals(false, viewModel.state.hasForecasts)
            assertEquals(1, storage.clearRequests)
            assertEquals(listOf(Zagreb), library.saved.value)
            assertEquals(listOf(Zagreb), library.recent.value)
        }

    @Test
    fun `failed clears are shown inline and retried`() =
        runTest(main.dispatcher) {
            var failRecents = true
            val failing =
                object : PlaceLibrary by library {
                    override suspend fun clearRecent() {
                        if (failRecents) throw PlaceWriteFailure()
                        library.clearRecent()
                    }
                }
            storage.failure = ForecastClearFailure()
            val viewModel = viewModel(places = failing)

            viewModel.messages.test {
                viewModel.clearRecentSearches()
                viewModel.clearForecasts()
                runCurrent()
                assertEquals(setOf(SettingsAction.CLEAR_RECENTS, SettingsAction.CLEAR_FORECASTS), viewModel.state.failed)
                assertEquals(true, viewModel.state.hasRecentSearches)
                assertEquals(true, viewModel.state.hasForecasts)
                expectNoEvents()

                failRecents = false
                storage.failure = null
                viewModel.retry(SettingsAction.CLEAR_RECENTS)
                runCurrent()
                assertEquals(SettingsMessage.RECENTS_CLEARED, awaitItem())
                viewModel.retry(SettingsAction.CLEAR_FORECASTS)
                runCurrent()
                assertEquals(SettingsMessage.FORECASTS_CLEARED, awaitItem())
            }
            assertEquals(emptySet<SettingsAction>(), viewModel.state.failed)
        }

    @Test
    fun `a confirmed clear finishes even when the screen is closed meanwhile`() =
        runTest(main.dispatcher) {
            val gate = CompletableDeferred<Unit>()
            val slow =
                object : PlaceLibrary by library {
                    override suspend fun clearRecent() {
                        gate.await()
                        library.clearRecent()
                    }
                }
            val viewModel = viewModel(places = slow)
            viewModel.clearRecentSearches()
            runCurrent()

            store.clear()
            gate.complete(Unit)
            runCurrent()

            assertTrue(library.recent.value.isEmpty())
        }

    @Test
    fun `rows are not offered before the data is read`() =
        runTest(main.dispatcher) {
            val viewModel = SettingsViewModel(consent, library, storage, FakeNetworkMonitor())

            assertNull(viewModel.state.hasRecentSearches)
            assertNull(viewModel.state.hasForecasts)
            assertEquals(DiagnosticsSetting.Loading, viewModel.state.diagnostics)
            assertFalse(viewModel.state.failed.any())
        }
}
