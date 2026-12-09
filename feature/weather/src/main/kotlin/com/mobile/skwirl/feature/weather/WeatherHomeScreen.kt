package com.mobile.skwirl.feature.weather

import androidx.activity.compose.ReportDrawn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.mobile.skwirl.feature.weather.dashboard.WeatherDashboardViewModel
import com.mobile.skwirl.feature.weather.dashboard.WeatherMessage
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import com.mobile.skwirl.feature.weather.dashboard.ui.DashboardDimens
import com.mobile.skwirl.feature.weather.dashboard.ui.HomeMenu
import com.mobile.skwirl.feature.weather.dashboard.ui.WeatherDashboard
import com.mobile.skwirl.feature.weather.location.WelcomeLocation
import com.mobile.skwirl.feature.weather.search.ui.SearchTransition
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Test tag of the polite refresh announcement used when an indefinite snackbar occupies the snackbar host. */
internal const val REFRESH_ANNOUNCEMENT_TAG = "refreshAnnouncement"

private const val ANNOUNCEMENT_DURATION_MILLIS = 5_000L
private const val ZERO_WIDTH_SPACE = "\u200B"

/**
 * Entry point of the Weather destination: the dashboard of [WeatherDashboardViewModel].
 *
 * Screens draw edge to edge and apply the window insets themselves; the app shell has already consumed those covered
 * by its navigation bar or rail. A refresh that succeeds is confirmed with a "Forecast updated" snackbar (spoken once),
 * or via an independent polite live region when an indefinite Undo snackbar is visible; failures are already announced
 * by the banner, so they are not repeated (SCREENS.md §1.4).
 *
 * @param onSearch opens search (the place selector and the welcome block's "Search for a place").
 * @param searchTransition the host's scopes for the selector → search field transform; `null` for none.
 * @param plainHeading the place name is a plain heading, not the selector (the expanded list pane selects places).
 * @param saveAction the app bar's save control, drawn in the bar's current ink.
 * @param snackbars where this screen's snackbars show; the host shares it for "Removed {place}".
 * @param welcomeLocation "Use my location" of the welcome block (no place yet); composed only there.
 * @param menu the app bar's "More options"; `null` for none.
 * @param savedPlacesOpen delays keyboard focus restoration until the modal sheet has closed.
 */
@Composable
fun WeatherHomeScreen(
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    searchTransition: SearchTransition? = null,
    plainHeading: Boolean = false,
    saveAction: (@Composable (ink: Color) -> Unit)? = null,
    snackbars: SnackbarHostState = remember { SnackbarHostState() },
    viewModel: WeatherDashboardViewModel = hiltViewModel(),
    welcomeLocation: @Composable () -> Unit = { WelcomeLocation() },
    menu: HomeMenu? = null,
    savedPlacesOpen: Boolean = false,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Fully drawn = first meaningful screen: forecast content, or the first-run welcome (no place yet). Never Loading/Error.
    if (state is WeatherUiState.Content || state is WeatherUiState.NoPlace) ReportDrawn()
    val scope = rememberCoroutineScope()
    val noBrowser = stringResource(R.string.settings_link_failed)
    val updated = stringResource(R.string.weather_forecast_updated)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var fallbackAnnouncement by remember { mutableStateOf<String?>(null) }
    var fallbackAnnouncementCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(fallbackAnnouncementCount) {
        if (fallbackAnnouncementCount == 0) return@LaunchedEffect
        fallbackAnnouncement = if (fallbackAnnouncementCount % 2 == 1) updated else "$updated$ZERO_WIDTH_SPACE"
        delay(ANNOUNCEMENT_DURATION_MILLIS)
        fallbackAnnouncement = null
    }

    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.messages.collect { message ->
                if (message is WeatherMessage.ForecastUpdated) {
                    val active = snackbars.currentSnackbarData
                    // Keep an indefinite Undo snackbar intact and still speak the completion politely.
                    if (active?.visuals?.duration == SnackbarDuration.Indefinite) {
                        fallbackAnnouncementCount++
                    } else {
                        fallbackAnnouncement = null
                        active?.dismiss()
                        launch { snackbars.showSnackbar(updated) }
                    }
                }
            }
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        WeatherDashboard(
            state = state,
            onRefresh = viewModel::refresh,
            onRetry = viewModel::retry,
            onSearch = onSearch,
            searchTransition = searchTransition,
            plainHeading = plainHeading,
            saveAction = saveAction,
            welcomeLocation = welcomeLocation,
            menu = menu,
            savedPlacesOpen = savedPlacesOpen,
            onAttributionError = { scope.launch { snackbars.showSnackbar(noBrowser) } },
        )
        RefreshAnnouncement(fallbackAnnouncement)
        SnackbarHost(
            hostState = snackbars,
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing),
        )
    }
}

@Composable
private fun RefreshAnnouncement(announcement: String?) {
    if (announcement == null) return
    Box(
        Modifier
            .testTag(REFRESH_ANNOUNCEMENT_TAG)
            .size(DashboardDimens.StatusNode)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = announcement
            },
    )
}
