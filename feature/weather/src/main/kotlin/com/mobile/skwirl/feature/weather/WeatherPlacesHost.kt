package com.mobile.skwirl.feature.weather

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import com.mobile.skwirl.core.domain.place.SavedForecastReader
import com.mobile.skwirl.core.domain.place.libraryKey
import com.mobile.skwirl.feature.weather.dashboard.PresentationDispatcher
import com.mobile.skwirl.feature.weather.dashboard.ui.WidthClass
import com.mobile.skwirl.feature.weather.dashboard.ui.currentWindowWidthClass
import com.mobile.skwirl.feature.weather.search.ui.PlaceSearchScreen
import com.mobile.skwirl.feature.weather.search.ui.SearchTransition
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel
    @Inject
    constructor(
        val library: PlaceLibrary,
        private val forecasts: SavedForecastReader,
        private val clock: Clock,
        @PresentationDispatcher private val dispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        fun summary(place: Place) =
            kotlinx.coroutines.flow
                .combine(forecasts.observe(place), minuteTicks(clock)) { forecast, now ->
                    savedSummary(place, forecast, now)
                }.flowOn(dispatcher)

        fun choose(
            place: Place,
            done: () -> Unit,
        ) = change {
            library.choose(place)
            done()
        }

        fun save(
            place: Place,
            save: Boolean,
            done: () -> Unit = {},
        ) = change {
            library.setSaved(place, save)
            done()
        }

        fun move(
            place: Place,
            up: Boolean,
        ) = change { library.move(place, up) }

        private fun change(action: suspend () -> Unit) =
            viewModelScope.launch {
                try {
                    action()
                } catch (_: PlaceWriteFailure) {
                    // The shared library problem is displayed by the active screen.
                }
            }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherPlacesHost(
    onSearch: () -> Unit,
    searchTransition: SearchTransition?,
    modifier: Modifier = Modifier,
    model: LibraryViewModel = hiltViewModel(),
) {
    val places by model.library.saved.collectAsStateWithLifecycle(emptyList())
    val selected by model.library.selected.collectAsStateWithLifecycle(null)
    val expanded = currentWindowWidthClass() == WidthClass.EXPANDED
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    val openSearch = {
        showSheet = false
        if (expanded) searching = true else onSearch()
    }
    val problem by model.library.problem.collectAsStateWithLifecycle()
    if (!searching) LibraryProblemDialog(problem, model.library::dismissProblem)
    BackHandler(expanded && searching) { searching = false }
    val list: @Composable (Modifier) -> Unit = { modifier ->
        val actions =
            SavedActions(
                move = { place, up -> model.move(place, up) },
                setSaved = { place, saved, done -> model.save(place, saved, done) },
                search = openSearch,
                choose = { model.choose(it) { showSheet = false } },
            )
        SavedPlaces(places, selected, model::summary, actions, modifier)
    }
    Row(modifier) {
        if (expanded) {
            val pane = Modifier.weight(1f).fillMaxHeight()
            if (searching) {
                PlaceSearchScreen(onSelectPlace = { searching = false }, onBack = { searching = false }, modifier = pane)
            } else {
                list(pane.statusBarsPadding())
            }
        }
        WeatherHomeScreen(
            onSearch = { if (expanded || selected == null) openSearch() else showSheet = true },
            modifier = Modifier.weight(if (expanded) 2f else 1f),
            searchTransition = searchTransition.takeUnless { expanded },
            plainHeading = expanded,
            saveAction = {
                selected?.let { place ->
                    val saved = places.any { it.sameCity(place) }
                    TextButton(onClick = { model.save(place, !saved) }) {
                        Text(stringResource(if (saved) R.string.places_unsave else R.string.places_save))
                    }
                }
            },
        )
    }
    if (showSheet && !expanded) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }) { list(Modifier.fillMaxWidth()) }
    }
}

private fun Place.sameCity(other: Place) = libraryKey() == other.libraryKey()

private class SavedActions(
    val move: (Place, Boolean) -> Unit,
    val setSaved: (Place, Boolean, () -> Unit) -> Unit,
    val search: () -> Unit,
    val choose: (Place) -> Unit,
)

@Composable
private fun SavedPlaces(
    places: List<Place>,
    selected: Place?,
    summary: (Place) -> Flow<SavedSummary>,
    actions: SavedActions,
    modifier: Modifier = Modifier,
) {
    var removed by remember { mutableStateOf<Place?>(null) }
    LazyColumn(modifier.padding(SkwirlTheme.spacing.space4)) {
        item {
            Text(
                stringResource(R.string.places_title),
                style = SkwirlTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            TextButton(onClick = actions.search) { Text(stringResource(R.string.weather_search_for_place)) }
            removed?.let { place ->
                Snackbar(
                    action = {
                        TextButton(
                            onClick = { actions.setSaved(place, true) { removed = null } },
                        ) { Text(stringResource(R.string.places_undo)) }
                    },
                    dismissAction = { TextButton(onClick = { removed = null }) { Text(stringResource(R.string.places_dismiss)) } },
                ) { Text(stringResource(R.string.places_removed, place.name)) }
            }
            if (places.isEmpty()) Text(stringResource(R.string.places_empty))
        }
        itemsIndexed(places, key = { _, place -> place.libraryKey() }) { index, place ->
            val options =
                buildList {
                    if (index > 0) add(PlaceOption(stringResource(R.string.places_up)) { actions.move(place, true) })
                    if (index < places.lastIndex) add(PlaceOption(stringResource(R.string.places_down)) { actions.move(place, false) })
                    add(PlaceOption(stringResource(R.string.places_unsave)) { actions.setSaved(place, false) { removed = place } })
                }
            SavedPlaceRow(place, selected?.sameCity(place) == true, remember(place) { summary(place) }, options, actions.choose)
        }
    }
}

private class PlaceOption(
    val label: String,
    val invoke: () -> Unit,
)

@Composable
private fun SavedPlaceRow(
    place: Place,
    isSelected: Boolean,
    summary: Flow<SavedSummary>,
    options: List<PlaceOption>,
    choose: (Place) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth()) {
        TextButton(
            onClick = { choose(place) },
            modifier =
                Modifier.weight(1f).semantics {
                    selected = isSelected
                    customActions =
                        options.map { option ->
                            CustomAccessibilityAction(option.label) {
                                option.invoke()
                                true
                            }
                        }
                },
        ) {
            Column {
                Text(place.name)
                place.region?.let { Text(it) }
                place.country?.let { Text(it) }
                SavedSummaryText(summary)
            }
        }
        Column {
            TextButton(onClick = { menu = true }) { Text(stringResource(R.string.places_manage, place.name)) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                options.forEach { option ->
                    DropdownMenuItem(text = { Text(option.label) }, onClick = {
                        menu = false
                        option.invoke()
                    })
                }
            }
        }
    }
}
