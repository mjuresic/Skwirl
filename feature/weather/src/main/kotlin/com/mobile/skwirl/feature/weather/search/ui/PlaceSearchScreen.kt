package com.mobile.skwirl.feature.weather.search.ui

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
import com.mobile.skwirl.feature.weather.search.PlaceSearchEvent
import com.mobile.skwirl.feature.weather.search.PlaceSearchViewModel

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
 * @param onSelectPlace the user chose this place; the host shows it on the Weather home and closes search.
 * @param onBack close search without choosing; the Weather home keeps its place.
 */
@Composable
fun PlaceSearchScreen(
    onSelectPlace: (Place) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    transition: SearchTransition? = null,
    viewModel: PlaceSearchViewModel = hiltViewModel(),
) {
    val problem by viewModel.libraryProblem.collectAsStateWithLifecycle(null)
    com.mobile.skwirl.feature.weather
        .LibraryProblemDialog(problem, viewModel::dismissLibraryProblem)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Restored by the view model's SavedStateHandle as well, so both agree after process death.
    val restored = remember(viewModel) { viewModel.query.value }
    val query = rememberTextFieldState(initialText = restored)
    LaunchedEffect(viewModel, query) {
        snapshotFlow { query.text.toString() }.collect(viewModel::onQueryChanged)
    }
    val currentOnSelectPlace by rememberUpdatedState(onSelectPlace)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                if (event is PlaceSearchEvent.PlaceSelected) currentOnSelectPlace(event.place)
            }
        }
    }
    val actions =
        remember(viewModel, onBack) {
            PlaceSearchActions(
                onBack = onBack,
                onSelect = viewModel::select,
                onRetry = viewModel::retry,
                onClearRecents = viewModel::clearRecentSearches,
            )
        }
    PlaceSearch(state = state, query = query, actions = actions, modifier = modifier, transition = transition)
}
