package com.mobile.skwirl.feature.weather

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibraryProblem
import com.mobile.skwirl.feature.weather.dashboard.ui.DashboardDimens
import com.mobile.skwirl.feature.weather.dashboard.ui.HomeMenu
import com.mobile.skwirl.feature.weather.dashboard.ui.WidthClass
import com.mobile.skwirl.feature.weather.dashboard.ui.currentWindowWidthClass
import com.mobile.skwirl.feature.weather.dashboard.ui.sheetEdgePath
import com.mobile.skwirl.feature.weather.places.SaveToggleButton
import com.mobile.skwirl.feature.weather.places.SaveToggleUi
import com.mobile.skwirl.feature.weather.places.SavedPlacesActions
import com.mobile.skwirl.feature.weather.places.SavedPlacesList
import com.mobile.skwirl.feature.weather.places.SavedPlacesUi
import com.mobile.skwirl.feature.weather.places.SavedPlacesViewModel
import com.mobile.skwirl.feature.weather.search.ui.PlaceSearchScreen
import com.mobile.skwirl.feature.weather.search.ui.SearchTransition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The Weather destination with its saved places (SCREENS.md §1.2, §3): on compact and medium widths the dashboard, with
 * saved places in a bottom sheet opened from the place selector; on expanded widths a 360 dp list pane beside the
 * forecast, where search also opens, keeping the forecast visible. The app bar's bookmark saves or removes the shown
 * place; removing offers Undo until dismissed. With [onSettings], the app bar has "More options" (SCREENS.md §0).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherPlacesHost(
    onSearch: () -> Unit,
    searchTransition: SearchTransition?,
    modifier: Modifier = Modifier,
    onSettings: (() -> Unit)? = null,
    model: SavedPlacesViewModel = hiltViewModel(),
) {
    // The list itself (rows and their cache read) is collected only where it is shown: the open sheet or the pane.
    val toggle by model.saveToggle.collectAsStateWithLifecycle()
    val selected by model.selected.collectAsStateWithLifecycle()
    val offline by model.isOffline.collectAsStateWithLifecycle()
    val problem by model.problem.collectAsStateWithLifecycle()
    val expanded = currentWindowWidthClass() == WidthClass.EXPANDED
    val host = rememberPlacesHostState(onSearch)
    SideEffect { host.expanded = expanded }
    val undo = rememberUndo(model, host.scope)
    val menu = remember(onSettings, expanded, host) { onSettings?.let { homeMenu(it, expanded, host) } }
    // A failed read shows in the list (error + Retry) while the list is on screen; otherwise in a dialog with Retry.
    // In-pane search shows its own library dialog.
    val paneSearching = expanded && host.searching
    val listOnScreen = if (expanded) !host.searching else host.showSheet
    val listShowsProblem = listOnScreen && problem == PlaceLibraryProblem.READ
    if (!paneSearching && !listShowsProblem) {
        LibraryProblemDialog(problem, model::dismissProblem)
    }
    Row(modifier) {
        if (expanded) {
            val actions = remember(model, host, undo) { listActions(model, host, undo, inSheet = false) }
            PlacesPane(model.state, offline, host, actions)
        }
        WeatherHomeScreen(
            onSearch = { if (expanded || selected == null) host.openSearch() else host.showSheet = true },
            modifier = Modifier.weight(1f),
            searchTransition = searchTransition.takeUnless { expanded },
            plainHeading = expanded,
            saveAction = remember(toggle, model, host, undo) { toggle?.let { saveAction(it, model, host, undo) } },
            snackbars = host.screenSnackbars,
            menu = menu,
            savedPlacesOpen = host.showSheet && !expanded,
        )
    }
    if (host.showSheet && !expanded) {
        val actions = remember(model, host, undo) { listActions(model, host, undo, inSheet = true) }
        PlacesSheet(model.state, offline, host, actions)
    }
}

/**
 * Where saved places show and what is open: the sheet, or search in the expanded list pane. Created once per screen, so
 * its snackbar hosts (and a pending "Removed {name}" with Undo) survive crossing the expanded width.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Stable
internal class PlacesHostState(
    val scope: CoroutineScope,
    val sheetState: SheetState,
    sheetOpen: MutableState<Boolean>,
    searchOpen: MutableState<Boolean>,
    private val onSearch: () -> Unit,
) {
    var showSheet by sheetOpen
    var searching by searchOpen

    /** The current width class; read when an action runs. */
    var expanded = false
    val screenSnackbars = SnackbarHostState()
    val sheetSnackbars = SnackbarHostState()

    /** Hides the sheet, then runs [after], only when hiding finished (not when it was interrupted or cancelled). */
    fun closeSheet(after: () -> Unit = {}) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { cause ->
            if (cause == null) {
                sheetDismissed()
                after()
            }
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
internal fun rememberPlacesHostState(onSearch: () -> Unit): PlacesHostState {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetOpen = rememberSaveable { mutableStateOf(false) }
    val searchOpen = rememberSaveable { mutableStateOf(false) }
    val currentOnSearch by rememberUpdatedState(onSearch)
    return remember(scope, sheetState) {
        PlacesHostState(scope, sheetState, sheetOpen, searchOpen) { currentOnSearch() }
    }
}

/** In the expanded layout the list pane is already on screen, so the menu offers only Settings. */
private fun homeMenu(
    onSettings: () -> Unit,
    expanded: Boolean,
    host: PlacesHostState,
) = HomeMenu(onSettings, onSavedPlaces = if (expanded) null else ({ host.showSheet = true }))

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
    state: StateFlow<SavedPlacesUi>,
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
        // A new search each time it opens: closing clears the query (PlaceSearchScreen `inPane`).
        PlaceSearchScreen(onSelectPlace = { host.searching = false }, onBack = { host.searching = false }, modifier = pane, inPane = true)
    } else {
        val places by state.collectAsStateWithLifecycle()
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

/**
 * The compact sheet: closes via ✕, back, scrim or handle; its own snackbar host sits above the rows, which keep room
 * for the snackbar's measured height (two lines at 200 % font included). The dark theme's 1 dp lit top edge matches
 * the dashboard and search sheets (VISUAL_DIRECTION.md §3.3).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlacesSheet(
    state: StateFlow<SavedPlacesUi>,
    offline: Boolean,
    host: PlacesHostState,
    actions: SavedPlacesActions,
) {
    val places by state.collectAsStateWithLifecycle()
    val colors = SkwirlTheme.colors
    val edgeWidth = SkwirlTheme.sizes.sheetEdge
    val corner = DashboardDimens.SheetCorner
    ModalBottomSheet(
        onDismissRequest = host::sheetDismissed,
        sheetState = host.sheetState,
        shape = RoundedCornerShape(topStart = corner, topEnd = corner),
        containerColor = colors.sheet,
        // The lit edge is drawn by the drag-handle slot, which sits at the sheet surface's top, so it follows the sheet
        // while it opens, drags or scales with predictive back instead of staying at the window top.
        dragHandle = {
            Box(
                modifier =
                    Modifier.fillMaxWidth().drawWithCache {
                        val stroke = edgeWidth.toPx()
                        val path = sheetEdgePath(size.width, corner.toPx(), stroke / 2)
                        onDrawWithContent {
                            drawContent()
                            drawPath(path, colors.sheetEdge, style = Stroke(stroke))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { BottomSheetDefaults.DragHandle() }
        },
    ) {
        val density = LocalDensity.current
        var snackbarHeight by remember { mutableIntStateOf(0) }
        val gap = SkwirlTheme.spacing.space2
        Box(Modifier.fillMaxWidth()) {
            SavedPlacesList(
                state = places,
                offline = offline,
                title = stringResource(R.string.places_title),
                actions = actions,
                modifier = Modifier.fillMaxWidth(),
                contentPadding =
                    PaddingValues(
                        bottom =
                            if (snackbarHeight >
                                0
                            ) {
                                with(density) { snackbarHeight.toDp() } + gap * 2
                            } else {
                                0.dp
                            },
                    ),
            )
            SnackbarHost(
                host.sheetSnackbars,
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(gap)
                    .onSizeChanged { snackbarHeight = it.height },
            )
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
