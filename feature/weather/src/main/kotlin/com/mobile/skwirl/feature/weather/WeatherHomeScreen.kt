package com.mobile.skwirl.feature.weather

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.mobile.skwirl.feature.weather.dashboard.WeatherDashboardViewModel
import com.mobile.skwirl.feature.weather.dashboard.WeatherMessage
import com.mobile.skwirl.feature.weather.dashboard.ui.WeatherDashboard
import com.mobile.skwirl.feature.weather.search.ui.PlaceSelectionHandoff
import com.mobile.skwirl.feature.weather.search.ui.SearchTransition
import kotlinx.coroutines.flow.filter

/**
 * Entry point of the Weather destination: the dashboard of [WeatherDashboardViewModel].
 *
 * Screens draw edge to edge and apply the window insets themselves; the app shell has already consumed those covered
 * by its navigation bar or rail. A refresh the user asked for that succeeds is confirmed with a "Forecast updated"
 * snackbar (spoken once); failures are already announced by the banner, so they are not repeated (SCREENS.md §1.4).
 *
 * @param onSearch opens search (the place selector and the welcome block's "Search for a place").
 * @param placeSelections a place chosen in search is taken from here and shown, exactly that place.
 * @param searchTransition the host's scopes for the selector → search field transform; `null` for none.
 */
@Composable
fun WeatherHomeScreen(
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    placeSelections: PlaceSelectionHandoff? = null,
    searchTransition: SearchTransition? = null,
    viewModel: WeatherDashboardViewModel = hiltViewModel(),
) {
    if (placeSelections != null) {
        LaunchedEffect(viewModel, placeSelections) {
            snapshotFlow { placeSelections.hasPending }
                .filter { it }
                .collect { placeSelections.take()?.let(viewModel::selectPlace) }
        }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val updated = stringResource(R.string.weather_forecast_updated)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.messages.collect { message ->
                if (message is WeatherMessage.ForecastUpdated) snackbars.showSnackbar(updated)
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
        )
        SnackbarHost(
            hostState = snackbars,
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing),
        )
    }
}
