package com.mobile.skwirl.feature.journey

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.skwirl.core.designsystem.component.hasSkwirlMascotRoom
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.JourneyInputs
import com.mobile.skwirl.core.domain.journey.SavedJourney
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.feature.journey.checkpoints.ALONG_THE_WAY_KEY
import com.mobile.skwirl.feature.journey.checkpoints.AlongTheWay
import com.mobile.skwirl.feature.journey.checkpoints.CHECKPOINT_DETAIL_KEY
import com.mobile.skwirl.feature.journey.checkpoints.CheckpointDetail
import com.mobile.skwirl.feature.journey.checkpoints.labelRes
import com.mobile.skwirl.feature.journey.checkpoints.mapLabels
import com.mobile.skwirl.feature.journey.departure.DepartureControlActions
import com.mobile.skwirl.feature.journey.departure.JourneyDepartureControls
import com.mobile.skwirl.feature.journey.departure.SmartDepartureCard
import com.mobile.skwirl.feature.journey.planner.JourneyDraft
import com.mobile.skwirl.feature.journey.planner.JourneyForm
import com.mobile.skwirl.feature.journey.planner.JourneyPlacePicker
import com.mobile.skwirl.feature.journey.planner.JourneySearch
import com.mobile.skwirl.feature.journey.planner.JourneySearchState
import com.mobile.skwirl.feature.journey.planner.PickerActions
import com.mobile.skwirl.feature.journey.planner.PlaceSlot
import com.mobile.skwirl.feature.journey.planner.labelRes
import com.mobile.skwirl.feature.journey.route.ForecastAbout
import com.mobile.skwirl.feature.journey.route.JourneyRouteMap
import com.mobile.skwirl.feature.journey.route.RouteMapContent
import com.mobile.skwirl.feature.journey.route.RouteStatus
import com.mobile.skwirl.feature.journey.route.RouteSummary
import com.mobile.skwirl.feature.journey.trips.SavedTripsCard
import com.mobile.skwirl.feature.journey.trips.SavedTripsSheet
import com.mobile.skwirl.feature.journey.trips.TripNoticeEffect
import com.mobile.skwirl.feature.journey.trips.savedTrip
import java.time.Instant

/** Entry point for the Journey navigation key. The app supplies its configured demo preset. */
@Composable
fun JourneyScreen(
    krkToZagreb: (Instant) -> JourneyInputs,
    modifier: Modifier = Modifier,
    onSettings: (() -> Unit)? = null,
) {
    JourneyScreenContent(krkToZagreb, onSettings, modifier)
}

@Composable
private fun JourneyScreenContent(
    krkToZagreb: (Instant) -> JourneyInputs,
    onSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
    model: JourneyViewModel = hiltViewModel(),
) {
    val state by model.state.collectAsStateWithLifecycle()
    val search by model.search.state.collectAsStateWithLifecycle()
    val savedTrips by model.savedTrips.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    TripNoticeEffect(model.notices, snackbars, model::undoRemoveTrip)
    JourneyPlanner(
        state = state,
        actions =
            JourneyActions(
                choosePlace = model.search::open,
                addStop = model::addStop,
                moveStop = model::moveStop,
                removeStop = model::removeStop,
                setMinutes = model::setMinutes,
                departure = model::changeDeparture,
                now = model::now,
                usePreset = { model.usePreset(krkToZagreb) },
                newTrip = model::newJourney,
                plan = model::plan,
                selectCheckpoint = model::selectCheckpoint,
                setStarted = model::setStarted,
                mapDraw = model::onMapDrawn,
                trips =
                    SavedTripActions(
                        toggle = model::toggleSavedTrip,
                        open = model::openSavedTrip,
                        remove = model::removeSavedTrip,
                    ),
                departureControls =
                    DepartureControlActions(
                        select = model::selectDepartureSlot,
                        finish = model::finishDepartureSelection,
                        refresh = model::refreshDepartureAnchor,
                        deadline = model::setArrivalDeadline,
                    ),
                settings = onSettings,
            ),
        modifier = modifier,
        routeMap = { ready, labels, select, onDraw, mapModifier ->
            JourneyRouteMap(ready, labels, select, onDraw, mapModifier)
        },
        savedTrips = savedTrips,
        snackbars = snackbars,
    )
    search?.let { picker ->
        val stopNumber = state.draft.stops.indexOfFirst { PlaceSlot.Stop(it.id) == picker.slot } + 1
        PlacePickerFor(model.search, picker, stopNumber, model::choosePlace)
    }
}

/** The place search sheet for the slot being chosen. */
@Composable
private fun PlacePickerFor(
    search: JourneySearch,
    picker: JourneySearchState,
    stopNumber: Int,
    select: (Place) -> Unit,
) {
    val language = journeyLocale().language
    JourneyPlacePicker(
        state = picker,
        fieldLabel = stringResource(picker.slot.labelRes(), stopNumber),
        actions =
            PickerActions(
                query = { search.query(it, language) },
                submit = { search.query(picker.query, language, immediate = true) },
                select = select,
                dismiss = search::close,
            ),
    )
}

internal data class JourneyActions(
    val choosePlace: (PlaceSlot) -> Unit = {},
    val addStop: () -> Unit = {},
    val moveStop: (Int, Boolean) -> Unit = { _, _ -> },
    val removeStop: (Int) -> Unit = {},
    val setMinutes: (Int, String) -> Unit = { _, _ -> },
    val departure: (Instant?) -> Unit = {},
    val now: () -> Instant = { Instant.EPOCH },
    val usePreset: () -> Unit = {},
    /** Clears the trip and the form, keeping the default origin. */
    val newTrip: () -> Unit = {},
    val plan: () -> Unit = {},
    val selectCheckpoint: (Long) -> Unit = {},
    val setStarted: (Boolean) -> Unit = {},
    val departureControls: DepartureControlActions = DepartureControlActions(),
    val mapDraw: (() -> Unit)? = null,
    val trips: SavedTripActions = SavedTripActions(),
    /** Opens Settings (V-013); null hides the action. */
    val settings: (() -> Unit)? = null,
)

internal data class SavedTripActions(
    val toggle: () -> Unit = {},
    val open: (SavedJourney) -> Unit = {},
    val remove: (SavedJourney) -> Unit = {},
)

internal const val JOURNEY_SUMMARY_KEY = "route-summary"
internal const val JOURNEY_LIST_TAG = "journey-list"

private val MapHeight = 220.dp

/**
 * Journey shares Weather's layout (V-006): the trip's sky as the hero with the mascot standing on the sheet, then the
 * sheet: map, trip at a glance, departure tools, the checkpoint strip and the selected checkpoint.
 */
@Composable
internal fun JourneyPlanner(
    state: JourneyUiState,
    actions: JourneyActions,
    modifier: Modifier = Modifier,
    routeMap: RouteMapContent? = null,
    savedTrips: List<SavedJourney> = emptyList(),
    snackbars: SnackbarHostState = remember { SnackbarHostState() },
) {
    val spacing = SkwirlTheme.spacing
    val ready = state.planning as? PlanningState.Ready
    var editing by remember(ready?.plan) { mutableStateOf(false) }
    var savedTripsOpen by rememberSaveable { mutableStateOf(false) }
    val canOpenSavedTrips = savedTrips.isNotEmpty() && ready?.started != true
    val startedForm = state.draft.destination != null || state.draft.stops.isNotEmpty()
    val draftTrip = remember(state.draft) { state.draft.savedTrip() }
    PlannerSheet(modifier) {
        val showMascot = hasSkwirlMascotRoom(maxHeight)
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val listState = rememberLazyListState()
        // As soon as the list moves, the status bar gets an opaque sheet band so scrolled text never runs under its icons.
        val scrolled by remember {
            derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 }
        }
        LazyColumn(
            state = listState,
            modifier =
                Modifier
                    .fillMaxSize()
                    .testTag(JOURNEY_LIST_TAG)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .imePadding(),
            contentPadding = PaddingValues(bottom = bottom + spacing.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.space4),
        ) {
            item(key = "hero") {
                JourneyHero(
                    state = state,
                    showMascot = showMascot,
                    editing = editing,
                    toggleEditing = { editing = !editing },
                    now = actions.now(),
                    tripSaved = draftTrip?.let { it in savedTrips },
                    toggleSaved = actions.trips.toggle,
                    onSettings = actions.settings,
                    openSavedTrips = { savedTripsOpen = true }.takeIf { canOpenSavedTrips },
                    newTrip = actions.newTrip.takeIf { ready != null || startedForm },
                )
            }
            if (ready == null && savedTrips.isNotEmpty()) {
                item(key = "saved-trips") {
                    SavedTripsCard(savedTrips, actions.trips.open, actions.trips.remove, Modifier.journeySheetItem())
                }
            }
            if (ready == null || (editing && !ready.started)) {
                item(key = "route-setup") { JourneyForm(state, actions, Modifier.journeySheetItem()) }
            }
            if (ready == null) {
                item(key = JOURNEY_SUMMARY_KEY) { RouteStatus(state.planning, Modifier.journeySheetItem()) }
            } else {
                journeyResults(ready, state.draft, actions, routeMap)
            }
        }
        PlannerOverlays(scrolled, snackbars)
    }
    if (savedTripsOpen && canOpenSavedTrips) SavedTripsSheet(savedTrips, actions.trips) { savedTripsOpen = false }
}

/** The sheet behind the planner; it sets its own text colour, as the app's scaffold does, so tests and previews match. */
@Composable
private fun PlannerSheet(
    modifier: Modifier = Modifier,
    content: @Composable BoxWithConstraintsScope.() -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides SkwirlTheme.colorScheme.onBackground) {
        BoxWithConstraints(modifier.fillMaxSize().background(SkwirlTheme.colors.sheet), content = content)
    }
}

@Composable
private fun BoxScope.PlannerOverlays(
    scrolled: Boolean,
    snackbars: SnackbarHostState,
) {
    if (scrolled) {
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(SkwirlTheme.colors.sheet))
    }
    SnackbarHost(
        snackbars,
        Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(SkwirlTheme.spacing.space4),
    )
}

private fun LazyListScope.journeyResults(
    ready: PlanningState.Ready,
    draft: JourneyDraft,
    actions: JourneyActions,
    routeMap: RouteMapContent?,
) {
    if (routeMap != null) {
        item(key = "route-map") {
            Column(Modifier.journeySheetItem(), verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space1)) {
                routeMap(
                    ready,
                    mapLabels(ready.evaluation, draft),
                    actions.selectCheckpoint,
                    actions.mapDraw,
                    Modifier.fillMaxWidth().height(MapHeight).clip(JourneyCardShape),
                )
                Text(
                    stringResource(R.string.journey_map_attribution),
                    style = SkwirlTheme.typography.labelSmall,
                    color = SkwirlTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    item(key = JOURNEY_SUMMARY_KEY) {
        RouteSummary(
            planning = ready,
            setStarted = actions.setStarted,
            modifier = Modifier.journeySheetItem(),
            onMapDraw = if (routeMap == null) actions.mapDraw else null,
        )
    }
    if (!ready.started) {
        item(key = "departure-controls") {
            JourneyDepartureControls(ready, actions.departureControls, actions.now(), Modifier.journeySheetItem())
        }
        item(key = "smart-departure") {
            SmartDepartureCard(ready, actions.departureControls, Modifier.journeySheetItem())
        }
    }
    item(key = ALONG_THE_WAY_KEY) {
        AlongTheWay(ready.evaluation, draft, ready.selectedCheckpointId, actions.selectCheckpoint, roadside = ready.roadside)
    }
    item(key = CHECKPOINT_DETAIL_KEY) {
        CheckpointDetail(ready.evaluation, draft, ready.selectedCheckpointId, Modifier.journeySheetItem(), ready.roadside, ready.road)
    }
    item(key = "forecast-evidence") {
        ForecastAbout(ready.evaluation, Modifier.journeySheetItem())
    }
}
