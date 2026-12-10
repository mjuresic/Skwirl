package com.mobile.skwirl.feature.weather.settings

import androidx.compose.runtime.Immutable

/** The crash and performance reports setting (SCREENS.md §4). */
internal sealed interface DiagnosticsSetting {
    /** This build has no telemetry backend: there is no switch, and nothing is sent. */
    data object Unavailable : DiagnosticsSetting

    /** The stored choice is not read yet: the switch is disabled. */
    data object Loading : DiagnosticsSetting

    data class Choice(
        val enabled: Boolean,
    ) : DiagnosticsSetting
}

/**
 * Settings keeps Language and About only (V-013).
 *
 * @property diagnosticsFailed the last attempt to save the reports choice failed, shown inline with Retry.
 */
@Immutable
internal data class SettingsUiState(
    val diagnostics: DiagnosticsSetting = DiagnosticsSetting.Loading,
    val diagnosticsFailed: Boolean = false,
)
