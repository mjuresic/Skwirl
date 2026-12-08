package com.mobile.skwirl.feature.weather

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibraryProblem
import com.mobile.skwirl.feature.weather.dashboard.BannerKind
import com.mobile.skwirl.feature.weather.dashboard.WeatherDashboardViewModel
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import com.mobile.skwirl.feature.weather.dashboard.ui.WidthClass
import com.mobile.skwirl.feature.weather.dashboard.ui.currentWindowWidthClass
import com.mobile.skwirl.feature.weather.places.PlacesDimens
import com.mobile.skwirl.feature.weather.places.SaveToggleButton
import com.mobile.skwirl.feature.weather.places.SaveToggleUi
import com.mobile.skwirl.feature.weather.places.SavedPlacesActions
import com.mobile.skwirl.feature.weather.places.SavedPlacesList
import com.mobile.skwirl.feature.weather.places.SavedPlacesUi
import com.mobile.skwirl.feature.weather.places.SavedPlacesViewModel
import com.mobile.skwirl.feature.weather.search.ui.PlaceSearchScreen
import com.mobile.skwirl.feature.weather.search.ui.SearchTransition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The Weather destination with its saved places (SCREENS.md §1.2, §3): on compact and medium widths the dashboard, with
 * saved places in a bottom sheet opened from the place selector; on expanded widths a 360 dp list pane beside the
 * forecast, where search also opens, keeping the forecast visible. The app bar's bookmark saves or removes the shown
 * place; removing offers Undo until dismissed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherPlacesHost(
    onSearch: () -> Unit,
    searchTransition: SearchTransition?,
    modifier: Modifier = Modifier,
    model: SavedPlacesViewModel = hiltViewModel(),
    dashboard: WeatherDashboardViewModel = hiltViewModel(),
) {
    val places by model.state.collectAsStateWithLifecycle()
    val toggle by model.saveToggle.collectAsStateWithLifecycle()
    val selected by model.selected.collectAsStateWithLifecycle()
    val dashboardState by dashboard.uiState.collectAsStateWithLifecycle()
    val problem by model.problem.collectAsStateWithLifecycle()
    val offline = dashboardState.isOffline()
    val expanded = currentWindowWidthClass() == WidthClass.EXPANDED
    val host = rememberPlacesHostState(expanded, onSearch)
    val undo = rememberUndo(model, host.scope)
    // A failed read is shown in the list itself when the list is on screen; everything else in a dialog.
    val listShowsProblem = (expanded || host.showSheet) && problem == PlaceLibraryProblem.READ
    if (!host.searching && !listShowsProblem) {
        LibraryProblemDialog(problem, model::dismissProblem)
    }
    BackHandler(expanded && host.searching) { host.searching = false }
    Row(modifier) {
        if (expanded) {
            val actions = remember(model, host, undo) { listActions(model, host, undo, inSheet = false) }
            PlacesPane(places, offline, host, actions)
        }
        WeatherHomeScreen(
            onSearch = { if (expanded || selected == null) host.openSearch() else host.showSheet = true },
            modifier = Modifier.weight(1f),
            searchTransition = searchTransition.takeUnless { expanded },
            plainHeading = expanded,
            saveAction = remember(toggle, undo) { toggle?.let { saveAction(it, model, host, undo) } },
            snackbars = host.screenSnackbars,
        )
    }
    if (host.showSheet && !expanded) {
        val actions = remember(model, host, undo) { listActions(model, host, undo, inSheet = true) }
        PlacesSheet(places, offline, host, actions)
    }
}

/** Where saved places show and what is open: the sheet, or search in the expanded list pane. */
@OptIn(ExperimentalMaterial3Api::class)
@Stable
private class PlacesHostState(
    val scope: CoroutineScope,
    val sheetState: SheetState,
    sheetOpen: MutableState<Boolean>,
    searchOpen: MutableState<Boolean>,
    private val expanded: Boolean,
    private val onSearch: () -> Unit,
) {
    var showSheet by sheetOpen
    var searching by searchOpen
    val screenSnackbars = SnackbarHostState()
    val sheetSnackbars = SnackbarHostState()

    fun closeSheet(after: () -> Unit = {}) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            sheetDismissed()
            after()
        }
    }

    fun sheetDismissed() {
        showSheet = false
        sheetSnackbars.currentSnackbarData?.dismiss()
    }

    fun openSearch() {
        when {
            expanded -> searching = true
            showSheet -> closeSheet(onSearch)
            else -> onSearch()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberPlacesHostState(
    expanded: Boolean,
    onSearch: () -> Unit,
): PlacesHostState {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetOpen = rememberSaveable { mutableStateOf(false) }
    val searchOpen = rememberSaveable { mutableStateOf(false) }
    val currentOnSearch by rememberUpdatedState(onSearch)
    return remember(scope, sheetState, expanded) {
        PlacesHostState(scope, sheetState, sheetOpen, searchOpen, expanded) { currentOnSearch() }
    }
}

private fun listActions(
    model: SavedPlacesViewModel,
    host: PlacesHostState,
    undo: (SnackbarHostState, Place, Int) -> Unit,
    inSheet: Boolean,
) = SavedPlacesActions(
    select = { row ->
        model.choose(row.place)
        if (inSheet) host.closeSheet()
    },
    search = host::openSearch,
    move = { row, up -> model.move(row.place, up) },
    remove = { row ->
        val snackbars = if (inSheet) host.sheetSnackbars else host.screenSnackbars
        model.remove(row.place) { index -> undo(snackbars, row.place, index) }
    },
    retry = model::dismissProblem,
    close = if (inSheet) ({ host.closeSheet() }) else null,
)

private fun saveAction(
    toggle: SaveToggleUi,
    model: SavedPlacesViewModel,
    host: PlacesHostState,
    undo: (SnackbarHostState, Place, Int) -> Unit,
): @Composable (Color) -> Unit =
    { ink ->
        SaveToggleButton(
            name = toggle.place.name,
            isSaved = toggle.isSaved,
            onToggle = { save ->
                if (save) {
                    model.save(toggle.place)
                } else {
                    model.remove(toggle.place) { index -> undo(host.screenSnackbars, toggle.place, index) }
                }
            },
            ink = ink,
        )
    }

/** The expanded list pane (VISUAL_DIRECTION.md §4.3): 360 dp on `surfaceContainerLow`, 16 radius; search opens in it. */
@Composable
private fun PlacesPane(
    places: SavedPlacesUi,
    offline: Boolean,
    host: PlacesHostState,
    actions: SavedPlacesActions,
) {
    val pane =
        Modifier
            .width(SkwirlTheme.sizes.listPaneWidth)
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Start))
            .padding(SkwirlTheme.spacing.space2)
            .clip(SkwirlTheme.shapes.large)
            .background(SkwirlTheme.colorScheme.surfaceContainerLow)
    if (host.searching) {
        PlaceSearchScreen(onSelectPlace = { host.searching = false }, onBack = { host.searching = false }, modifier = pane)
    } else {
        SavedPlacesList(
            state = places,
            offline = offline,
            title = stringResource(R.string.places_pane_title),
            actions = actions,
            modifier = pane,
            contentPadding = WindowInsets.navigationBars.asPaddingValues(),
        )
    }
}

/** The compact sheet: closes via ✕, back, scrim or handle; its own snackbar host sits above the rows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlacesSheet(
    places: SavedPlacesUi,
    offline: Boolean,
    host: PlacesHostState,
    actions: SavedPlacesActions,
) {
    ModalBottomSheet(
        onDismissRequest = host::sheetDismissed,
        sheetState = host.sheetState,
        containerColor = SkwirlTheme.colors.sheet,
    ) {
        Box(Modifier.fillMaxWidth()) {
            SavedPlacesList(
                state = places,
                offline = offline,
                title = stringResource(R.string.places_title),
                actions = actions,
                modifier = Modifier.fillMaxWidth(),
                // Room under the "Removed {name}" snackbar, so it never covers the last row.
                contentPadding =
                    PaddingValues(
                        bottom = if (host.sheetSnackbars.currentSnackbarData != null) PlacesDimens.SnackbarClearance else 0.dp,
                    ),
            )
            SnackbarHost(host.sheetSnackbars, Modifier.align(Alignment.BottomCenter).padding(SkwirlTheme.spacing.space2))
        }
    }
}

/** Shows "Removed {name}" with Undo until dismissed; Undo saves the place again where it was. One at a time. */
@Composable
private fun rememberUndo(
    model: SavedPlacesViewModel,
    scope: CoroutineScope,
): (SnackbarHostState, Place, Int) -> Unit {
    val resources = LocalResources.current
    return remember(model, scope, resources) {
        { host, place, index ->
            scope.launch {
                host.currentSnackbarData?.dismiss()
                val result =
                    host.showSnackbar(
                        message = resources.getString(R.string.places_removed, place.name),
                        actionLabel = resources.getString(R.string.places_undo),
                        withDismissAction = true,
                        duration = SnackbarDuration.Indefinite,
                    )
                if (result == SnackbarResult.ActionPerformed) model.undoRemove(place, index)
            }
        }
    }
}

/** The dashboard found the device offline on its last attempt (SCREENS.md §3 "Offline" line). */
private fun WeatherUiState.isOffline(): Boolean =
    when (this) {
        is WeatherUiState.Content -> bannerMessage?.kind == BannerKind.OFFLINE
        is WeatherUiState.Error -> isOffline
        else -> false
    }
