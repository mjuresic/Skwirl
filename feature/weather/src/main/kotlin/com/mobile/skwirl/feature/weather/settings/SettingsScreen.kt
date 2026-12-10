package com.mobile.skwirl.feature.weather.settings

import android.app.LocaleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.skwirl.feature.weather.R
import kotlinx.coroutines.launch

/**
 * Settings: language and about, with the data sources page (SCREENS.md §4, V-013), connected to [SettingsViewModel].
 *
 * @param versionName the app's version, which only the app module knows.
 */
@Composable
fun SettingsScreen(
    versionName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val online by viewModel.isOnline.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val language = remember(context) { AppLanguage(context.getSystemService(LocaleManager::class.java)) }
    // Read again when Android delivers a new configuration, including a change made outside this screen.
    var applicationLocales by remember(language, LocalConfiguration.current) { mutableStateOf(language.applicationLocales) }
    val offline = stringResource(R.string.settings_offline)
    val noBrowser = stringResource(R.string.settings_link_failed)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { applicationLocales = language.applicationLocales }

    Settings(
        state = state,
        actions =
            SettingsActions(
                back = onBack,
                setDiagnostics = viewModel::setDiagnosticsEnabled,
                retryDiagnostics = viewModel::retryDiagnostics,
                openLink = { url ->
                    val problem =
                        when {
                            !online -> offline
                            !context.openInBrowser(url) -> noBrowser
                            else -> null
                        }
                    if (problem != null) scope.launch { snackbars.showSnackbar(problem) }
                },
                setLanguage = { locales ->
                    if (locales.isEmpty) language.clear() else language.applicationLocales = locales
                    // An override can match the effective system language, leaving the configuration unchanged.
                    applicationLocales = language.applicationLocales
                },
            ),
        versionName = versionName,
        applicationLocales = applicationLocales,
        modifier = modifier,
        snackbars = snackbars,
    )
}

/** `false` when no app can show web pages. */
internal fun Context.openInBrowser(url: String): Boolean =
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
