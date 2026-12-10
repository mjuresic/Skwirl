package com.mobile.skwirl.feature.weather.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.domain.network.NetworkMonitor
import com.mobile.skwirl.core.domain.privacy.TelemetryConsent
import com.mobile.skwirl.core.domain.privacy.TelemetryConsentWriteFailure
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * State holder of Settings (SPEC §9.1; SCREENS.md §4; V-013): the crash and performance reports choice, offered only when
 * the build has a telemetry backend. A saved choice completes even if the screen is left while it runs.
 */
@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val consent: TelemetryConsent,
        networkMonitor: NetworkMonitor,
    ) : ViewModel() {
        private val failed = MutableStateFlow(false)
        private var requestedDiagnostics = false

        private val diagnostics: Flow<DiagnosticsSetting> =
            if (consent.isAvailable) {
                consent.enabled
                    .map<Boolean, DiagnosticsSetting> { DiagnosticsSetting.Choice(it) }
                    .onStart { emit(DiagnosticsSetting.Loading) }
            } else {
                flowOf(DiagnosticsSetting.Unavailable)
            }

        internal val uiState: StateFlow<SettingsUiState> =
            combine(diagnostics, failed, ::SettingsUiState)
                .distinctUntilChanged()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initialState())

        /** Read when a link is opened: offline, the app says so instead of leaving for a page that cannot load. */
        internal val isOnline: StateFlow<Boolean> =
            networkMonitor.isOnline.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), true)

        /** The latest position of the switch always wins; an earlier failure is made good by a later success. */
        fun setDiagnosticsEnabled(enabled: Boolean) {
            requestedDiagnostics = enabled
            failed.value = false
            viewModelScope.launch {
                withContext(NonCancellable) {
                    try {
                        consent.setEnabled(enabled)
                        failed.value = false
                    } catch (_: TelemetryConsentWriteFailure) {
                        failed.value = true
                    }
                }
            }
        }

        /** The inline Retry: the same choice again. */
        internal fun retryDiagnostics() = setDiagnosticsEnabled(requestedDiagnostics)

        private fun initialState() =
            SettingsUiState(if (consent.isAvailable) DiagnosticsSetting.Loading else DiagnosticsSetting.Unavailable)
    }
