package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.PlaceUi
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import kotlinx.coroutines.delay

/** How long "Forecast loaded for …" stays in the tree: long enough to be announced, then it is no stop of its own. */
private const val LOADED_STATUS_MILLIS = 5_000L

/** Remembers which load is under way, across recompositions, without causing any. */
private class LoadMemory {
    var awaiting: Any? = null
}

/** A loading state whose place is not known yet: the next forecast, whatever its place, ends it. */
private object AnyPlace

/**
 * The polite load announcement of SCREENS.md §1.4: "Loading forecast" while loading, then "Forecast loaded for Split"
 * once, when the first forecast for that place arrives after loading. Not for a refresh, a later update, or a forecast
 * shown straight from the cache. Decided during composition, so the same node changes its text and is announced.
 */
@Composable
internal fun rememberLoadStatus(state: WeatherUiState): String? {
    val memory = remember { LoadMemory() }
    val key = loadKey(state)
    val loadedPlace: PlaceUi? =
        remember(key) {
            val place = (state as? WeatherUiState.Content)?.place
            val awaited = memory.awaiting
            val arrived = place != null && (awaited == AnyPlace || awaited == place)
            memory.awaiting = (state as? WeatherUiState.Loading)?.let { it.place ?: AnyPlace }
            place.takeIf { arrived }
        }
    var expired by remember(key) { mutableStateOf(false) }
    if (loadedPlace != null) {
        LaunchedEffect(key) {
            delay(LOADED_STATUS_MILLIS)
            expired = true
        }
    }
    return when {
        state is WeatherUiState.Loading -> stringResource(R.string.weather_loading)
        loadedPlace != null && !expired -> stringResource(R.string.weather_forecast_loaded, loadedPlace.name)
        else -> null
    }
}

/** Changes with the phase or the place, not with a refresh or a new forecast for the same place. */
private fun loadKey(state: WeatherUiState): Any =
    when (state) {
        is WeatherUiState.Content -> "content" to state.place
        is WeatherUiState.Loading -> "loading" to state.place
        is WeatherUiState.Error -> "error" to state.place
        WeatherUiState.NoPlace -> "empty"
    }
