package com.mobile.skwirl.feature.journey

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.JourneyInputs
import java.time.Instant

/** Entry point for the Journey navigation key. The app supplies its configured demo preset. */
@Composable
fun JourneyScreen(
    krkToZagreb: (Instant) -> JourneyInputs,
    modifier: Modifier = Modifier,
) {
    JourneyScreenContent(krkToZagreb, modifier)
}

@Composable
private fun JourneyScreenContent(
    krkToZagreb: (Instant) -> JourneyInputs,
    modifier: Modifier = Modifier,
    model: JourneyViewModel = hiltViewModel(),
) {
    val state by model.state.collectAsStateWithLifecycle()
    val search by model.search.state.collectAsStateWithLifecycle()
    val language = journeyLocale().language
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
                plan = model::plan,
                selectCheckpoint = model::selectCheckpoint,
                setStarted = model::setStarted,
                mapTiming = model.mapTiming,
                departureControls =
                    DepartureControlActions(
                        select = model::selectDepartureSlot,
                        finish = model::finishDepartureSelection,
                        refresh = model::refreshDepartureAnchor,
                    ),
            ),
        modifier = modifier,
    )
    search?.let { picker ->
        val stopNumber = state.draft.stops.indexOfFirst { PlaceSlot.Stop(it.id) == picker.slot } + 1
        JourneyPlacePicker(
            state = picker,
            fieldLabel = stringResource(picker.slot.labelRes(), stopNumber),
            actions =
                PickerActions(
                    query = { model.search.query(it, language) },
                    submit = { model.search.query(picker.query, language, immediate = true) },
                    select = model::choosePlace,
                    dismiss = model.search::close,
                ),
        )
    }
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
    val plan: () -> Unit = {},
    val selectCheckpoint: (Long) -> Unit = {},
    val setStarted: (Boolean) -> Unit = {},
    val departureControls: DepartureControlActions = DepartureControlActions(),
    val mapTiming: JourneyMapTiming? = null,
)

internal const val JOURNEY_SUMMARY_KEY = "route-summary"

private val SplitPaneWidth = 760.dp
private val PlannerMaxWidth = 1040.dp

@Composable
internal fun JourneyPlanner(
    state: JourneyUiState,
    actions: JourneyActions,
    modifier: Modifier = Modifier,
) {
    val spacing = SkwirlTheme.spacing
    val ready = state.planning as? PlanningState.Ready
    val smartDeparture = rememberSmartDeparture(ready?.plan, actions.now)
    val mapDraw = remember(ready?.plan, actions.mapTiming) { actions.mapTiming?.let(::JourneyMapDraw) }
    Surface(
        modifier = modifier.fillMaxSize(),
        color = SkwirlTheme.colors.sheet,
        contentColor = SkwirlTheme.colorScheme.onSurface,
    ) {
        BoxWithConstraints(
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val expanded = maxWidth >= SplitPaneWidth
            LazyColumn(
                modifier = Modifier.widthIn(max = PlannerMaxWidth).fillMaxWidth(),
                contentPadding = PaddingValues(spacing.space4),
                verticalArrangement = Arrangement.spacedBy(spacing.space4),
            ) {
                item {
                    Text(
                        text = stringResource(R.string.journey_title),
                        modifier = Modifier.semantics { heading() },
                        style = SkwirlTheme.typography.headlineMedium,
                    )
                }
                if (!expanded && ready?.started != true) {
                    item(key = "route-setup") { JourneyForm(state, actions) }
                }
                item(key = JOURNEY_SUMMARY_KEY) {
                    if (expanded && ready?.started != true) {
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.space8)) {
                            JourneyForm(state, actions, modifier = Modifier.weight(1f))
                            PlannerRouteResult(state, actions, mapDraw, modifier = Modifier.weight(1f), showIdle = true)
                        }
                    } else {
                        PlannerRouteResult(state, actions, mapDraw)
                    }
                }
                if (ready != null) journeyResults(ready, state.draft, actions, smartDeparture)
            }
        }
    }
}

private fun LazyListScope.journeyResults(
    ready: PlanningState.Ready,
    draft: JourneyDraft,
    actions: JourneyActions,
    smartDeparture: SmartDepartureState?,
) {
    if (!ready.started) {
        item(key = "departure-controls") {
            JourneyDepartureControls(ready, actions.departureControls, actions.now())
        }
        if (smartDeparture != null) {
            item(key = "smart-departure") {
                SmartDepartureCard(ready, smartDeparture, actions.departureControls)
            }
        }
    }
    item(key = "timeline-heading") {
        Text(
            text = stringResource(R.string.journey_timeline),
            modifier = Modifier.semantics { heading() },
            style = SkwirlTheme.typography.headlineSmall,
        )
    }
    timelineZones(ready.evaluation, draft, ready.selectedCheckpointId, actions.selectCheckpoint)
}

@Composable
private fun PlannerRouteResult(
    state: JourneyUiState,
    actions: JourneyActions,
    mapDraw: JourneyMapDraw?,
    modifier: Modifier = Modifier,
    showIdle: Boolean = false,
) {
    when (val planning = state.planning) {
        is PlanningState.Ready -> RouteSummary(planning, actions.setStarted, modifier, mapDraw)
        else -> RouteStatus(planning, modifier, showIdle)
    }
}
