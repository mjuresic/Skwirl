package com.mobile.skwirl.feature.weather.settings

import android.os.LocaleList
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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

@Immutable
internal data class SettingsActions(
    val back: () -> Unit,
    val setDiagnostics: (Boolean) -> Unit,
    val retryDiagnostics: () -> Unit,
    val openLink: (String) -> Unit,
    val setLanguage: (LocaleList) -> Unit,
)

/**
 * Settings (SCREENS.md §4, trimmed by V-013): Language and About only, in a centred column of at most 640 dp. About opens
 * the Data sources page, where the attributions the data licences require and what each provider receives are kept.
 * Stateless apart from which page is open.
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
    var sources by rememberSaveable { mutableStateOf(false) }
    var returning by rememberSaveable { mutableStateOf(false) }
    val sourcesRow = remember { FocusRequester() }
    BackHandler(enabled = sources) {
        sources = false
        returning = true
    }
    Box(modifier.fillMaxSize().background(SkwirlTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            SettingsTopBar(
                title = if (sources) R.string.settings_sources else R.string.settings_title,
                onBack =
                    if (sources) {
                        {
                            sources = false
                            returning = true
                        }
                    } else {
                        actions.back
                    },
            )
            key(sources) {
                SettingsPage(Modifier.weight(1f)) {
                    if (sources) {
                        DataSources(reports = state.diagnostics != DiagnosticsSetting.Unavailable, onOpen = actions.openLink)
                    } else {
                        SettingsHeading(R.string.settings_language)
                        LanguageRows(applicationLocales, actions.setLanguage)
                        AboutSection(state, actions, versionName, AboutSources(sourcesRow) { sources = true })
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbars,
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing),
        )
    }
    if (!sources && returning) {
        // Keyboard and TalkBack focus go back to the row that opened the page.
        LaunchedEffect(Unit) {
            sourcesRow.requestFocus()
            returning = false
        }
    }
}

/** The "Data sources" row: where focus returns, and what opens the page. */
@Immutable
private data class AboutSources(
    val focus: FocusRequester,
    val open: () -> Unit,
)

/** A scrolling page of rows; each page starts at the top. */
@Composable
private fun SettingsPage(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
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
            content = content,
        )
    }
}

@Composable
private fun SettingsTopBar(
    @StringRes title: Int,
    onBack: () -> Unit,
) {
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
                text = stringResource(title),
                style = SkwirlTheme.typography.headlineSmall,
                color = SkwirlTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
}

/** The data sources page, the reports switch when this build can send reports, and the version. */
@Composable
private fun AboutSection(
    state: SettingsUiState,
    actions: SettingsActions,
    versionName: String,
    sources: AboutSources,
) {
    SettingsHeading(R.string.settings_about)
    ActionRow(
        title = stringResource(R.string.settings_sources),
        detail = stringResource(R.string.settings_sources_detail),
        enabled = true,
        focus = sources.focus,
        onClick = sources.open,
    )
    // Reports are opt-in (ADR-0006). A build without a backend sends nothing and shows no switch; with one, the switch
    // stays so that a choice made earlier can always be withdrawn.
    if (state.diagnostics != DiagnosticsSetting.Unavailable) {
        val enabled = (state.diagnostics as? DiagnosticsSetting.Choice)?.enabled == true
        val detail = stringResource(R.string.settings_diagnostics_detail)
        SwitchRow(
            title = stringResource(R.string.settings_diagnostics),
            // How turning it off takes effect only matters while it is on.
            detail = if (enabled) stringResource(R.string.settings_diagnostics_enabled_detail, detail) else detail,
            checked = enabled,
            enabled = state.diagnostics is DiagnosticsSetting.Choice,
            onChange = actions.setDiagnostics,
        )
        if (state.diagnosticsFailed) {
            InlineFailure(R.string.settings_diagnostics_failed, R.string.settings_diagnostics_retry, onRetry = actions.retryDiagnostics)
        }
    }
    InfoRow(stringResource(R.string.settings_version, versionName))
}

@Composable
internal fun SettingsHeading(
    @StringRes title: Int,
) {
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
