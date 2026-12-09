package com.mobile.skwirl.feature.weather.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.domain.network.NetworkMonitor
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.PlaceLibraryProblem
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import com.mobile.skwirl.core.domain.privacy.TelemetryConsent
import com.mobile.skwirl.core.domain.privacy.TelemetryConsentWriteFailure
import com.mobile.skwirl.core.domain.weather.ForecastClearFailure
import com.mobile.skwirl.core.domain.weather.ForecastStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * State holder of Settings (SPEC §9, §9.1; SCREENS.md §4): the telemetry choice and the two clear actions. Everything it
 * reads and writes is main-safe. A confirmed action completes even if the screen is left while it runs.
 */
@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val consent: TelemetryConsent,
        private val library: PlaceLibrary,
        private val forecasts: ForecastStorage,
        networkMonitor: NetworkMonitor,
    ) : ViewModel() {
        private val failed = MutableStateFlow(emptySet<SettingsAction>())
        private val running = mutableSetOf<SettingsAction>()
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
            combine(
                diagnostics,
                library.recent.map<_, Boolean?> { it.isNotEmpty() }.onStart { emit(null) },
                forecasts.hasForecasts.map<Boolean, Boolean?> { it }.onStart { emit(null) },
                failed,
            ) { setting, recents, stored, failures -> SettingsUiState(setting, recents, stored, failures) }
                .distinctUntilChanged()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initialState())

        private val confirmations = Channel<SettingsMessage>(capacity = Channel.CONFLATED)

        /** Confirmations of clear actions, each delivered to one collector once. */
        internal val messages: Flow<SettingsMessage> = confirmations.receiveAsFlow()

        /** True when the library could not be read; [retryLibrary] tries again. */
        internal val libraryUnreadable: Flow<Boolean> = library.problem.map { it == PlaceLibraryProblem.READ }

        /** Read when a link is opened: offline, the app says so instead of leaving for a page that cannot load. */
        internal val isOnline: StateFlow<Boolean> =
            networkMonitor.isOnline.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), true)

        fun setDiagnosticsEnabled(enabled: Boolean) {
            requestedDiagnostics = enabled
            attempt(SettingsAction.DIAGNOSTICS) { consent.setEnabled(enabled) }
        }

        fun clearRecentSearches() =
            attempt(SettingsAction.CLEAR_RECENTS) {
                library.clearRecent()
                confirmations.trySend(SettingsMessage.RECENTS_CLEARED)
            }

        fun clearForecasts() =
            attempt(SettingsAction.CLEAR_FORECASTS) {
                forecasts.clear()
                confirmations.trySend(SettingsMessage.FORECASTS_CLEARED)
            }

        /** The inline Retry: the same request again, already confirmed. */
        internal fun retry(action: SettingsAction) =
            when (action) {
                SettingsAction.DIAGNOSTICS -> setDiagnosticsEnabled(requestedDiagnostics)
                SettingsAction.CLEAR_RECENTS -> clearRecentSearches()
                SettingsAction.CLEAR_FORECASTS -> clearForecasts()
            }

        fun retryLibrary() = library.dismissProblem()

        private fun initialState() =
            SettingsUiState(if (consent.isAvailable) DiagnosticsSetting.Loading else DiagnosticsSetting.Unavailable)

        /** One run of each action at a time, except the switch, whose latest position must always win. */
        private fun attempt(
            action: SettingsAction,
            block: suspend () -> Unit,
        ) {
            if (action != SettingsAction.DIAGNOSTICS && !running.add(action)) return
            failed.update { it - action }
            viewModelScope.launch {
                withContext(NonCancellable) {
                    try {
                        block()
                        // An earlier attempt that failed meanwhile is made good by this one.
                        failed.update { it - action }
                    } catch (_: PlaceWriteFailure) {
                        // Shown inline here, so the library's own dialog is not wanted too.
                        library.dismissProblem()
                        failed.update { it + action }
                    } catch (_: ForecastClearFailure) {
                        failed.update { it + action }
                    } catch (_: TelemetryConsentWriteFailure) {
                        failed.update { it + action }
                    } finally {
                        running -= action
                    }
                }
            }
        }
    }
