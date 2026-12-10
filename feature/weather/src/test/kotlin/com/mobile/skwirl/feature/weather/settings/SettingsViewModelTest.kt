package com.mobile.skwirl.feature.weather.settings

import androidx.lifecycle.ViewModelStore
import com.mobile.skwirl.core.domain.privacy.TelemetryConsentWriteFailure
import com.mobile.skwirl.feature.weather.dashboard.FakeNetworkMonitor
import com.mobile.skwirl.feature.weather.dashboard.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val consent = FakeTelemetryConsent()
    private val store = ViewModelStore()

    private fun TestScope.viewModel(telemetry: FakeTelemetryConsent = consent): SettingsViewModel {
        val viewModel = SettingsViewModel(telemetry, FakeNetworkMonitor())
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
            assertTrue(viewModel.state.diagnosticsFailed)

            consent.failWrites = false
            viewModel.retryDiagnostics()
            runCurrent()
            assertEquals(DiagnosticsSetting.Choice(true), viewModel.state.diagnostics)
            assertFalse(viewModel.state.diagnosticsFailed)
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
            assertTrue(viewModel.state.diagnosticsFailed)
            second.complete(Unit)
            runCurrent()

            assertFalse(viewModel.state.diagnosticsFailed)
            assertEquals(DiagnosticsSetting.Choice(false), viewModel.state.diagnostics)
        }

    @Test
    fun `a build without telemetry has no switch`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel(telemetry = FakeTelemetryConsent(isAvailable = false))

            assertEquals(DiagnosticsSetting.Unavailable, viewModel.state.diagnostics)
        }

    @Test
    fun `a choice finishes saving even when the screen is closed meanwhile`() =
        runTest(main.dispatcher) {
            val gate = CompletableDeferred<Unit>()
            consent.beforeWrite = { gate.await() }
            val viewModel = viewModel()
            viewModel.setDiagnosticsEnabled(true)
            runCurrent()

            store.clear()
            gate.complete(Unit)
            runCurrent()

            assertEquals(listOf(true), consent.collection)
        }

    @Test
    fun `the switch is not offered before the choice is read`() =
        runTest(main.dispatcher) {
            val viewModel = SettingsViewModel(consent, FakeNetworkMonitor())

            assertEquals(DiagnosticsSetting.Loading, viewModel.state.diagnostics)
            assertFalse(viewModel.state.diagnosticsFailed)
        }
}
