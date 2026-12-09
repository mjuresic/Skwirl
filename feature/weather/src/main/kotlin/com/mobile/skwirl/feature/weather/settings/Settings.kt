package com.mobile.skwirl.feature.weather.settings

import android.os.LocaleList
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.component.SectionHeader
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.ui.DashboardDimens

/** Test tag of the scrolling page. */
internal const val SETTINGS_SCROLL_TAG = "settingsScroll"

internal const val OPEN_METEO_URL = "https://open-meteo.com/"
internal const val CC_BY_URL = "https://creativecommons.org/licenses/by/4.0/"
internal const val GEONAMES_URL = "https://www.geonames.org/"

@Immutable
internal data class SettingsActions(
    val back: () -> Unit,
    val setDiagnostics: (Boolean) -> Unit,
    val clearRecents: () -> Unit,
    val clearForecasts: () -> Unit,
    val retry: (SettingsAction) -> Unit,
    val openLink: (String) -> Unit,
    val setLanguage: (LocaleList) -> Unit,
)

/**
 * The one flat Settings page (SCREENS.md §4): privacy controls, what each provider receives, data sources and about, in
 * a centred column of at most 640 dp. Clearing asks first. Stateless apart from which question is open.
 */
@Composable
internal fun Settings(
    state: SettingsUiState,
    actions: SettingsActions,
    versionName: String,
    applicationLocales: LocaleList,
    modifier: Modifier = Modifier,
    snackbars: SnackbarHostState = remember { SnackbarHostState() },
) {
    var confirming by rememberSaveable { mutableStateOf<SettingsAction?>(null) }
    val recentsFocus = remember { FocusRequester() }
    val forecastsFocus = remember { FocusRequester() }
    Box(modifier.fillMaxSize().background(SkwirlTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            SettingsTopBar(actions.back)
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag(SETTINGS_SCROLL_TAG)
                        .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier
                        .widthIn(max = SkwirlTheme.sizes.contentMaxWidth)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                        .padding(bottom = SkwirlTheme.spacing.space8),
                ) {
                    SettingsHeading(R.string.settings_language)
                    LanguageRows(applicationLocales, actions.setLanguage)
                    PrivacySection(state, actions, ClearRequests({ confirming = it }, recentsFocus, forecastsFocus))
                    ProvidersSection()
                    SourcesSection(actions.openLink)
                    AboutSection(versionName)
                }
            }
        }
        SnackbarHost(
            hostState = snackbars,
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing),
        )
    }
    confirming?.let { action ->
        ConfirmClear(
            action = action,
            onDismiss = {
                confirming = null
                // Keyboard focus goes back to the row that asked.
                (if (action == SettingsAction.CLEAR_RECENTS) recentsFocus else forecastsFocus).requestFocus()
            },
            onConfirm = {
                confirming = null
                if (action == SettingsAction.CLEAR_RECENTS) actions.clearRecents() else actions.clearForecasts()
            },
        )
    }
}

/** How a clear row asks for its confirmation, and where focus returns. */
@Immutable
private data class ClearRequests(
    val ask: (SettingsAction) -> Unit,
    val recentsFocus: FocusRequester,
    val forecastsFocus: FocusRequester,
)

@Composable
private fun SettingsTopBar(onBack: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            modifier =
                Modifier
                    .widthIn(max = SkwirlTheme.sizes.contentMaxWidth)
                    .fillMaxWidth()
                    .heightIn(min = DashboardDimens.TopBar)
                    .padding(horizontal = SkwirlTheme.spacing.space1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                colors = IconButtonDefaults.iconButtonColors(contentColor = SkwirlTheme.colorScheme.onSurface),
                modifier = Modifier.skwirlFocusRing(SkwirlTheme.colorScheme.primary),
            ) {
                Icon(painter = painterResource(R.drawable.weather_ic_back), contentDescription = stringResource(R.string.settings_back))
            }
            Spacer(Modifier.width(SkwirlTheme.spacing.space1))
            Text(
                text = stringResource(R.string.settings_title),
                style = SkwirlTheme.typography.headlineSmall,
                color = SkwirlTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
}

@Composable
private fun PrivacySection(
    state: SettingsUiState,
    actions: SettingsActions,
    requests: ClearRequests,
) {
    SettingsHeading(R.string.settings_privacy)
    DiagnosticsRow(state.diagnostics, actions.setDiagnostics)
    if (SettingsAction.DIAGNOSTICS in state.failed) {
        InlineFailure(
            R.string.settings_diagnostics_failed,
            R.string.settings_diagnostics_retry,
            onRetry = { actions.retry(SettingsAction.DIAGNOSTICS) },
        )
    }
    ActionRow(
        title = stringResource(R.string.settings_clear_recents),
        detail =
            stringResource(
                if (state.hasRecentSearches == false) R.string.settings_no_recents else R.string.settings_saved_places_kept,
            ),
        enabled = state.hasRecentSearches == true,
        focus = requests.recentsFocus,
        onClick = { requests.ask(SettingsAction.CLEAR_RECENTS) },
    )
    if (SettingsAction.CLEAR_RECENTS in state.failed) {
        InlineFailure(
            R.string.settings_clear_recents_failed,
            R.string.settings_clear_recents_retry,
            onRetry = { actions.retry(SettingsAction.CLEAR_RECENTS) },
        )
    }
    ActionRow(
        title = stringResource(R.string.settings_clear_forecasts),
        detail =
            stringResource(
                if (state.hasForecasts == false) R.string.settings_no_forecasts else R.string.settings_saved_places_kept,
            ),
        enabled = state.hasForecasts == true,
        focus = requests.forecastsFocus,
        onClick = { requests.ask(SettingsAction.CLEAR_FORECASTS) },
    )
    if (SettingsAction.CLEAR_FORECASTS in state.failed) {
        InlineFailure(
            R.string.settings_clear_forecasts_failed,
            R.string.settings_clear_forecasts_retry,
            onRetry = { actions.retry(SettingsAction.CLEAR_FORECASTS) },
        )
    }
}

@Composable
private fun DiagnosticsRow(
    setting: DiagnosticsSetting,
    onChange: (Boolean) -> Unit,
) {
    val title = stringResource(R.string.settings_diagnostics)
    val detail = stringResource(R.string.settings_diagnostics_detail)
    if (setting == DiagnosticsSetting.Unavailable) {
        // No switch to offer: nothing could be sent (SCREENS.md §4).
        InfoRow(title, detail = detail, note = stringResource(R.string.settings_diagnostics_unavailable))
    } else {
        SwitchRow(
            title = title,
            detail = stringResource(R.string.settings_diagnostics_enabled_detail, detail),
            checked = (setting as? DiagnosticsSetting.Choice)?.enabled == true,
            enabled = setting is DiagnosticsSetting.Choice,
            onChange = onChange,
        )
    }
}

@Composable
private fun ProvidersSection() {
    SettingsHeading(R.string.settings_receives)
    InfoRow(R.string.settings_receives_forecast_title, R.string.settings_receives_forecast)
    InfoRow(R.string.settings_receives_zone_title, R.string.settings_receives_zone)
    InfoRow(R.string.settings_receives_search_title, R.string.settings_receives_search)
    InfoRow(R.string.settings_receives_geocoder_title, R.string.settings_receives_geocoder)
    InfoRow(R.string.settings_receives_reports_title, R.string.settings_receives_reports)
    InfoRow(R.string.settings_stored_title, R.string.settings_stored)
}

@Composable
private fun SourcesSection(onOpen: (String) -> Unit) {
    SettingsHeading(R.string.settings_sources)
    InfoRow(R.string.settings_source_weather_title, R.string.settings_source_weather)
    LinkRow(R.string.settings_link_open_meteo, OPEN_METEO_URL, onOpen)
    LinkRow(R.string.settings_link_licence, CC_BY_URL, onOpen)
    InfoRow(R.string.settings_source_search_title, R.string.settings_source_search)
    LinkRow(R.string.settings_link_geonames, GEONAMES_URL, onOpen)
    InfoRow(R.string.settings_source_geocoder_title, R.string.settings_source_geocoder)
}

@Composable
private fun AboutSection(versionName: String) {
    SettingsHeading(R.string.settings_about)
    // Q-004 replaces this with the licence list.
    InfoRow(R.string.settings_licences, R.string.settings_licences_pending)
    InfoRow(stringResource(R.string.settings_version, versionName))
}

@Composable
private fun SettingsHeading(title: Int) {
    SectionHeader(
        title = stringResource(title),
        modifier =
            Modifier.padding(
                start = SkwirlTheme.spacing.space4,
                end = SkwirlTheme.spacing.space4,
                top = SkwirlTheme.spacing.space6,
                bottom = SkwirlTheme.spacing.space2,
            ),
    )
}

@Composable
private fun ConfirmClear(
    action: SettingsAction,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val recents = action == SettingsAction.CLEAR_RECENTS
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (recents) R.string.settings_clear_recents_title else R.string.settings_clear_forecasts_title))
        },
        text = {
            Text(stringResource(if (recents) R.string.settings_clear_recents_message else R.string.settings_clear_forecasts_message))
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.settings_clear_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
    )
}
