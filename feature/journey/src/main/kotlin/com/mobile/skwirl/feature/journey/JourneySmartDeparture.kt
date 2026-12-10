package com.mobile.skwirl.feature.journey

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.component.HazardBadge
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.DepartureRecommendation
import com.mobile.skwirl.core.domain.journey.JourneyPlan
import com.mobile.skwirl.core.domain.journey.RankedDeparture
import com.mobile.skwirl.core.domain.journey.departureSlotIndices
import com.mobile.skwirl.core.domain.journey.evaluateDepartureSlot
import com.mobile.skwirl.core.domain.journey.rankDepartureSlots
import com.mobile.skwirl.core.domain.journey.recommendDeparture
import kotlinx.coroutines.yield
import java.time.Instant
import java.time.ZonedDateTime

/** Smart Departure state for one plan: ranked slots (null while ranking runs) and the optional arrival deadline. */
internal data class SmartDeparture(
    val ranked: List<RankedDeparture>? = null,
    val deadline: Instant? = null,
)

/** Replays every departure slot offline and ranks them. Yields between slots so a slider replay is not queued behind it. */
internal suspend fun rankPlanDepartures(
    plan: JourneyPlan,
    evaluatedAt: Instant,
): List<RankedDeparture> {
    val slots =
        departureSlotIndices.map { slot ->
            yield()
            plan.evaluateDepartureSlot(slot, evaluatedAt)
        }
    return rankDepartureSlots(slots)
}

@Composable
internal fun SmartDepartureCard(
    ready: PlanningState.Ready,
    actions: DepartureControlActions,
    modifier: Modifier = Modifier,
) {
    val state = ready.smartDeparture
    val format = rememberRouteFormat()
    JourneyCard(modifier) {
        Text(
            text = stringResource(R.string.journey_smart_title),
            modifier = Modifier.semantics { heading() },
            style = SkwirlTheme.typography.titleLarge,
        )
        val ranked = state.ranked
        if (ranked == null) {
            SmartDepartureStatus(R.string.journey_smart_loading)
        } else {
            val defaultDeadline =
                ready.plan.initialEvaluation.checkpoints
                    .last()
                    .assessed.checkpoint.localArrival
            when (val recommendation = recommendDeparture(ranked, state.deadline)) {
                DepartureRecommendation.Unavailable -> SmartDepartureStatus(R.string.journey_smart_unavailable)
                DepartureRecommendation.InsufficientForecast -> SmartDepartureStatus(R.string.journey_smart_unknown)
                DepartureRecommendation.NoFeasibleOption -> SmartDepartureStatus(R.string.journey_smart_no_feasible)
                is DepartureRecommendation.Available -> SmartDepartureOptions(ready, recommendation, format, actions)
            }
            DeadlineControls(state.deadline, defaultDeadline, format, ready.canAdjustDeparture, actions.deadline)
        }
    }
}

@Composable
private fun DeadlineControls(
    current: Instant?,
    defaultDeadline: ZonedDateTime,
    format: JourneyRouteFormat,
    enabled: Boolean,
    setDeadline: (Instant?) -> Unit,
) {
    var picker by remember(enabled) { mutableStateOf<ZonedDateTime?>(null) }
    var invalidTime by remember { mutableStateOf(false) }
    val deadline = current?.atZone(defaultDeadline.zone)
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        if (deadline != null) {
            JourneyIconLine(SkwirlIcons.Clock, stringResource(R.string.journey_smart_deadline_value, format.clock(deadline)))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
            TextButton(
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
                        setDeadline(null)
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
                    if (instant != null) setDeadline(instant)
                    picker = null
                },
                onDismiss = { picker = null },
            )
        }
    }
}

/** The best departure up front with one Apply; the reasons, ranking rule and alternatives sit behind "More options". */
@Composable
private fun SmartDepartureOptions(
    ready: PlanningState.Ready,
    recommendation: DepartureRecommendation.Available,
    format: JourneyRouteFormat,
    actions: DepartureControlActions,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val best = recommendation.options.first()
    val spacing = SkwirlTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.space3)) {
        Text(
            text = stringResource(R.string.journey_smart_best),
            style = SkwirlTheme.typography.labelLarge,
            color = SkwirlTheme.colorScheme.onSurfaceVariant,
        )
        SmartDepartureOption(best, format, ready, actions, prominent = true)
        JourneyExpander(
            expanded = expanded,
            toggle = { expanded = !expanded },
            collapsedLabel = stringResource(R.string.journey_more_options),
            expandedLabel = stringResource(R.string.journey_fewer_options),
        )
        if (expanded) {
            Text(
                stringResource(R.string.journey_smart_coverage, best.knownCheckpoints, best.totalCheckpoints),
                style = SkwirlTheme.typography.bodyMedium,
            )
            best.reasons.take(MAX_REASONS).forEach {
                JourneyIconLine(
                    iconRes = it.severity.level().iconRes,
                    tint = it.severity.accent(),
                    text =
                        stringResource(
                            R.string.journey_smart_reason,
                            stringResource(it.kind.labelRes()),
                            stringResource(it.severity.level().labelRes),
                        ),
                )
            }
            Text(
                stringResource(R.string.journey_smart_order),
                style = SkwirlTheme.typography.bodySmall,
                color = SkwirlTheme.colorScheme.onSurfaceVariant,
            )
            val alternatives = recommendation.options.drop(1).take(MAX_ALTERNATIVES)
            if (alternatives.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.journey_smart_alternatives),
                    style = SkwirlTheme.typography.titleSmall,
                    modifier = Modifier.semantics { heading() },
                )
                alternatives.forEach { SmartDepartureOption(it, format, ready, actions, prominent = false) }
            }
        }
    }
}

@Composable
private fun SmartDepartureOption(
    option: RankedDeparture,
    format: JourneyRouteFormat,
    ready: PlanningState.Ready,
    actions: DepartureControlActions,
    prominent: Boolean,
) {
    val zone = ready.plan.inputs.displayZone
    val spacing = SkwirlTheme.spacing
    val leave = option.departure.atZone(zone)
    val departure = format.clock(leave)
    val today =
        ready.evaluation.evaluatedAt
            .atZone(zone)
            .toLocalDate()
    val day = departureDay(leave, today, format)
    Column(verticalArrangement = Arrangement.spacedBy(spacing.space2)) {
        if (day != null) {
            Text(day, style = SkwirlTheme.typography.labelLarge, color = SkwirlTheme.colorScheme.primary)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.space3)) {
            Text(
                text = stringResource(R.string.journey_leave_arrive, departure, format.clock(option.arrival.atZone(zone))),
                style = if (prominent) SkwirlTheme.typography.titleLarge else SkwirlTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            HazardBadge(option.highestSeverity.level(), dataMissing = option.knownCheckpoints < option.totalCheckpoints)
        }
        if (option.reasons.isNotEmpty()) {
            Text(
                stringResource(
                    R.string.journey_smart_exposure,
                    format.duration(option.elevatedDuration),
                    format.distance(option.elevatedDistanceMeters),
                ),
                style = SkwirlTheme.typography.bodySmall,
                color = SkwirlTheme.colorScheme.onSurfaceVariant,
            )
        }
        val selection = ready.departure
        val applied = selection.evaluatedSlot == option.slot && selection.slot == option.slot && !selection.failed
        val label =
            when {
                applied -> stringResource(R.string.journey_smart_selected, departureControlTime(leave, today, format))

                // Smart Departure looks 24 h ahead, so a day label always means tomorrow.
                day != null -> stringResource(R.string.journey_smart_apply_tomorrow, departure)

                else -> stringResource(R.string.journey_smart_apply, departure)
            }
        val onClick = { actions.select(option.slot, true) }
        val enabled = ready.canAdjustDeparture && !applied
        if (prominent) {
            FilledTonalButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().journeyButton()) { Text(label) }
        } else {
            OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.journeyButton()) { Text(label) }
        }
    }
}

@Composable
private fun SmartDepartureStatus(message: Int) {
    Text(
        stringResource(message),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = SkwirlTheme.typography.bodyMedium,
    )
}

private const val MAX_ALTERNATIVES = 2
private const val MAX_REASONS = 3
