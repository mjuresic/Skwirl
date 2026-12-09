package com.mobile.skwirl.feature.weather.settings

import androidx.compose.runtime.Immutable

/** The crash and performance reports setting (SCREENS.md §4). */
internal sealed interface DiagnosticsSetting {
    /** This build has no telemetry backend: there is no switch. */
    data object Unavailable : DiagnosticsSetting

    /** The stored choice is not read yet: the switch is disabled. */
    data object Loading : DiagnosticsSetting

    data class Choice(
        val enabled: Boolean,
    ) : DiagnosticsSetting
}

/** What the user can do on Settings that can fail. */
internal enum class SettingsAction {
    DIAGNOSTICS,
    CLEAR_RECENTS,
    CLEAR_FORECASTS,
}

/**
 * @property hasRecentSearches `null` until read; `false` disables the clear row.
 * @property hasForecasts `null` until read; `false` disables the clear row.
 * @property failed actions whose last attempt failed, shown inline with Retry.
 */
@Immutable
internal data class SettingsUiState(
    val diagnostics: DiagnosticsSetting = DiagnosticsSetting.Loading,
    val hasRecentSearches: Boolean? = null,
    val hasForecasts: Boolean? = null,
    val failed: Set<SettingsAction> = emptySet(),
)

/** One-off confirmations. */
internal enum class SettingsMessage {
    RECENTS_CLEARED,
    FORECASTS_CLEARED,
}
