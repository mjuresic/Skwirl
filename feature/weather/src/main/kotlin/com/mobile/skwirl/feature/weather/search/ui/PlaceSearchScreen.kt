package com.mobile.skwirl.feature.weather.search.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.feature.weather.dashboard.ui.WidthClass
import com.mobile.skwirl.feature.weather.location.CurrentLocationViewModel
import com.mobile.skwirl.feature.weather.location.rememberCurrentLocation
import com.mobile.skwirl.feature.weather.search.PlaceSearchEvent
import com.mobile.skwirl.feature.weather.search.PlaceSearchViewModel
import kotlinx.coroutines.flow.Flow

/** Its own state holder: the welcome block behind the expanded list pane has another. */
private const val SEARCH_LOCATION_KEY = "weather.location.search"

/**
 * Entry point of city search (SCREENS.md §2) for the navigation host: [PlaceSearch] connected to
 * [PlaceSearchViewModel].
 *
 * The field's text lives in a [androidx.compose.foundation.text.input.TextFieldState], so typing never waits for the
 * view model; every change is forwarded to [PlaceSearchViewModel.onQueryChanged] (debounce, cancellation and
 * normalisation happen there). A place is chosen only by an explicit tap or Enter on a row: the view model then records
 * it as recent and emits [PlaceSearchEvent.PlaceSelected], which is passed to [onSelectPlace] while the screen is at
 * least started.
 *
 * "Use my location" is optional and never in the way: typing a query, picking a place or leaving cancels it, and a fix
 * that arrives after another choice is dropped. When it succeeds, search closes like after any choice.
 *
 * @param onSelectPlace the user chose this place; the host shows it on the Weather home and closes search.
 * @param onBack close search without choosing; the Weather home keeps its place.
 * @param inPane shown inside the expanded list pane: compact margins on the pane's plain ground, and system back closes
 *   it. The pane keeps the screen's view model, so every close (Back, a choice) clears the query: each opening is a
 *   new search with Saved and Recent.
 */
@Composable
fun PlaceSearchScreen(
    onSelectPlace: (Place) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    transition: SearchTransition? = null,
    inPane: Boolean = false,
    viewModel: PlaceSearchViewModel = hiltViewModel(),
    locationViewModel: CurrentLocationViewModel = hiltViewModel(key = SEARCH_LOCATION_KEY),
) {
    val problem by viewModel.libraryProblem.collectAsStateWithLifecycle(null)
    com.mobile.skwirl.feature.weather
        .LibraryProblemDialog(problem, viewModel::dismissLibraryProblem)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Restored by the view model's SavedStateHandle as well, so both agree after process death.
    val restored = remember(viewModel) { viewModel.query.value }
    val query = rememberTextFieldState(initialText = restored)
    ForwardQuery(query) { text ->
        viewModel.onQueryChanged(text)
        // Searching instead: a location request or its message goes away with the entry.
        if (text.trim().length >= PlaceSearchViewModel.MIN_QUERY_LENGTH) locationViewModel.cancel()
    }
    val currentOnBack by rememberUpdatedState(onBack)
    val currentOnSelect by rememberUpdatedState(onSelectPlace)
    val back: () -> Unit =
        remember(viewModel, locationViewModel, inPane) {
            {
                locationViewModel.cancel()
                if (inPane) viewModel.clearQuery()
                currentOnBack()
            }
        }
    val currentOnSelectPlace: (Place) -> Unit =
        remember(viewModel, inPane) {
            { place ->
                if (inPane) viewModel.clearQuery()
                currentOnSelect(place)
            }
        }
    BackHandler(enabled = inPane, onBack = back)
    CollectSelections(viewModel.events, currentOnSelectPlace)
    val location = rememberCurrentLocation(locationViewModel, onChoose = currentOnSelectPlace)
    val actions =
        remember(viewModel, locationViewModel, back) {
            PlaceSearchActions(
                onBack = back,
                onSelect = { place ->
                    locationViewModel.cancel()
                    viewModel.select(place)
                },
                onRetry = viewModel::retry,
                onClearRecents = viewModel::clearRecentSearches,
            )
        }
    if (inPane) {
        PlaceSearch(
            state = state,
            query = query,
            actions = actions,
            modifier = modifier,
            width = WidthClass.COMPACT,
            inPane = true,
            location = location,
        )
    } else {
        PlaceSearch(state = state, query = query, actions = actions, modifier = modifier, transition = transition, location = location)
    }
}

/** Reports the field's text, now and on every edit. */
@Composable
private fun ForwardQuery(
    query: TextFieldState,
    onQueryChange: (String) -> Unit,
) {
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(query) {
        snapshotFlow { query.text.toString() }.collect { currentOnQueryChange(it) }
    }
}

/** Passes the recorded selection on, only while the screen is at least started. */
@Composable
private fun CollectSelections(
    events: Flow<PlaceSearchEvent>,
    onSelectPlace: (Place) -> Unit,
) {
    val currentOnSelect by rememberUpdatedState(onSelectPlace)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(events, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            events.collect { event ->
                if (event is PlaceSearchEvent.PlaceSelected) currentOnSelect(event.place)
            }
        }
    }
}
