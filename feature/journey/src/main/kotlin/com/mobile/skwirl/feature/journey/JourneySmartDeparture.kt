package com.mobile.skwirl.feature.journey

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.DepartureRecommendation
import com.mobile.skwirl.core.domain.journey.JourneyPlan
import com.mobile.skwirl.core.domain.journey.RankedDeparture
import com.mobile.skwirl.core.domain.journey.departureSlotIndices
import com.mobile.skwirl.core.domain.journey.evaluateDepartureSlot
import com.mobile.skwirl.core.domain.journey.rankDepartureSlots
import com.mobile.skwirl.core.domain.journey.recommendDeparture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

internal class SmartDepartureState {
    var ranked by mutableStateOf<List<RankedDeparture>?>(null)
    var deadline by mutableStateOf<Instant?>(null)
}

@Composable
internal fun rememberSmartDeparture(
    plan: JourneyPlan?,
    now: () -> Instant,
): SmartDepartureState? {
    val state = remember(plan) { SmartDepartureState() }
    val currentNow by rememberUpdatedState(now)
    LaunchedEffect(plan) {
        if (plan == null) return@LaunchedEffect
        val evaluatedAt = currentNow()
        state.ranked =
            withContext(Dispatchers.Default) {
                val slots =
                    departureSlotIndices.map { slot ->
                        ensureActive()
                        plan.evaluateDepartureSlot(slot, evaluatedAt)
                    }
                rankDepartureSlots(slots)
            }
    }
    return state.takeIf { plan != null }
}

@Composable
internal fun SmartDepartureCard(
    ready: PlanningState.Ready,
    state: SmartDepartureState,
    actions: DepartureControlActions,
) {
    val zone = ready.plan.inputs.displayZone
    val format = rememberRouteFormat()
    val spacing = SkwirlTheme.spacing
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(spacing.space4),
            verticalArrangement = Arrangement.spacedBy(spacing.space2),
        ) {
            Text(
                text = stringResource(R.string.journey_smart_title),
                modifier = Modifier.semantics { heading() },
                style = SkwirlTheme.typography.titleLarge,
            )
            Text(stringResource(R.string.journey_smart_fixed_duration))
            val ranked = state.ranked
            if (ranked == null) {
                SmartDepartureStatus(R.string.journey_smart_loading)
            } else {
                val defaultDeadline =
                    ready.plan.initialEvaluation.checkpoints
                        .last()
                        .assessed.checkpoint.localArrival
                DeadlineControls(state, defaultDeadline, format, ready.canAdjustDeparture)
                when (val recommendation = recommendDeparture(ranked, state.deadline)) {
                    DepartureRecommendation.Unavailable -> SmartDepartureStatus(R.string.journey_smart_unavailable)
                    DepartureRecommendation.InsufficientForecast -> SmartDepartureStatus(R.string.journey_smart_unknown)
                    DepartureRecommendation.NoFeasibleOption -> SmartDepartureStatus(R.string.journey_smart_no_feasible)
                    is DepartureRecommendation.Available -> SmartDepartureOptions(ready, recommendation, zone, format, actions)
                }
            }
        }
    }
}

@Composable
private fun DeadlineControls(
    state: SmartDepartureState,
    defaultDeadline: ZonedDateTime,
    format: JourneyRouteFormat,
    enabled: Boolean,
) {
    var picker by remember(state, enabled) { mutableStateOf<ZonedDateTime?>(null) }
    var invalidTime by remember(state) { mutableStateOf(false) }
    val deadline = state.deadline?.atZone(defaultDeadline.zone)
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        if (deadline != null) Text(stringResource(R.string.journey_smart_deadline_value, format.localTime(deadline)))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
            OutlinedButton(
                onClick = {
                    picker = deadline ?: defaultDeadline
                    invalidTime = false
                },
                enabled = enabled,
                modifier = Modifier.journeyButton(),
            ) {
                Text(stringResource(R.string.journey_smart_deadline_set))
            }
            if (deadline != null) {
                TextButton(
                    onClick = {
                        state.deadline = null
                        invalidTime = false
                    },
                    enabled = enabled,
                    modifier = Modifier.journeyButton(),
                ) {
                    Text(stringResource(R.string.journey_smart_deadline_clear))
                }
            }
        }
        if (invalidTime) FieldError(stringResource(R.string.journey_departure_gap))
        picker?.let {
            DepartureDialogs(
                initial = it,
                onSelect = { instant ->
                    invalidTime = instant == null
                    if (instant != null) state.deadline = instant
                    picker = null
                },
                onDismiss = { picker = null },
            )
        }
    }
}

@Composable
private fun SmartDepartureOptions(
    ready: PlanningState.Ready,
    recommendation: DepartureRecommendation.Available,
    zone: ZoneId,
    format: JourneyRouteFormat,
    actions: DepartureControlActions,
) {
    val best = recommendation.options.first()
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        Text(
            text = stringResource(R.string.journey_smart_best),
            style = SkwirlTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        SmartDepartureOption(best, zone, format, ready, actions)
        best.reasons.take(MAX_REASONS).forEach {
            Text(
                stringResource(
                    R.string.journey_smart_reason,
                    stringResource(it.kind.labelRes()),
                    stringResource(it.severity.level().labelRes),
                ),
            )
        }
        Text(stringResource(R.string.journey_smart_order))
        val alternatives = recommendation.options.drop(1).take(MAX_ALTERNATIVES)
        if (alternatives.isNotEmpty()) {
            Text(
                text = stringResource(R.string.journey_smart_alternatives),
                style = SkwirlTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            alternatives.forEach { SmartDepartureOption(it, zone, format, ready, actions) }
        }
    }
}

@Composable
private fun SmartDepartureOption(
    option: RankedDeparture,
    zone: ZoneId,
    format: JourneyRouteFormat,
    ready: PlanningState.Ready,
    actions: DepartureControlActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        val departure = format.localTime(option.departure.atZone(zone))
        Text(stringResource(R.string.journey_checkpoint_departure, departure))
        Text(stringResource(R.string.journey_checkpoint_eta, format.localTime(option.arrival.atZone(zone))))
        Text(stringResource(R.string.journey_smart_coverage, option.knownCheckpoints, option.totalCheckpoints))
        Text(stringResource(option.highestSeverity.level().labelRes))
        if (option.reasons.isNotEmpty()) {
            Text(
                stringResource(
                    R.string.journey_smart_exposure,
                    format.duration(option.elevatedDuration),
                    format.distance(option.elevatedDistanceMeters),
                ),
            )
        }
        val selection = ready.departure
        val applied = selection.evaluatedSlot == option.slot && selection.slot == option.slot && !selection.failed
        OutlinedButton(
            onClick = { actions.select(option.slot, true) },
            enabled = ready.canAdjustDeparture && !applied,
            modifier = Modifier.journeyButton(),
        ) {
            Text(
                if (applied) {
                    stringResource(R.string.journey_smart_selected, departure)
                } else {
                    stringResource(R.string.journey_smart_apply, departure)
                },
            )
        }
    }
}

@Composable
private fun SmartDepartureStatus(message: Int) {
    Text(stringResource(message), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

private const val MAX_ALTERNATIVES = 2
private const val MAX_REASONS = 3
