package com.mobile.skwirl.feature.journey.departure

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.departureSlotIndices
import com.mobile.skwirl.feature.journey.JourneyCard
import com.mobile.skwirl.feature.journey.PlanningState
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.planner.JourneyButtonShape
import com.mobile.skwirl.feature.journey.planner.JourneyTouchTarget
import com.mobile.skwirl.feature.journey.planner.journeyButton
import com.mobile.skwirl.feature.journey.route.DepartureControlStatus
import com.mobile.skwirl.feature.journey.route.JourneyRouteFormat
import com.mobile.skwirl.feature.journey.route.rememberRouteFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.math.roundToInt

internal data class DepartureControlActions(
    val select: (slot: Int, commit: Boolean) -> Unit = { _, _ -> },
    val finish: () -> Unit = {},
    val refresh: () -> Unit = {},
    val deadline: (Instant?) -> Unit = {},
)

@Composable
internal fun JourneyDepartureControls(
    ready: PlanningState.Ready,
    actions: DepartureControlActions,
    now: Instant,
    modifier: Modifier = Modifier,
) {
    val inputs = ready.plan.inputs
    val zone = inputs.displayZone
    val anchor = inputs.departure.atZone(zone)
    val selection = ready.departure
    val localNow = now.atZone(zone)
    val selected = departureSlotLocalTime(anchor, selection.slot)
    val arrival =
        ready.evaluation.checkpoints
            .last()
            .assessed.checkpoint.localArrival
    val format = rememberRouteFormat()
    val departureText = departureControlTime(selected, localNow.toLocalDate(), format)
    val spacing = SkwirlTheme.spacing
    var pickerOpen by remember(ready.plan, ready.refreshing) { mutableStateOf(false) }
    val arrivalText = departureControlTime(arrival, localNow.toLocalDate(), format)
    JourneyCard(modifier) {
        Text(
            text = stringResource(R.string.journey_adjust_departure),
            modifier = Modifier.semantics { heading() },
            style = SkwirlTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.journey_leave_arrive, departureText, arrivalText),
            style = SkwirlTheme.typography.titleMedium,
        )
        if (ready.isDeparturePending) {
            Text(stringResource(R.string.journey_departure_updating), style = SkwirlTheme.typography.bodyMedium)
        }
        DepartureSlider(selection.slot, departureText, !ready.refreshing, actions)
        DepartureButtons(
            slot = selection.slot,
            enabled = !ready.refreshing,
            actions = actions,
            openPicker = { pickerOpen = true },
        )
        DepartureControlStatus(ready, localNow, format)
    }
    if (pickerOpen) {
        DepartureSlotPicker(
            anchor = anchor,
            today = localNow.toLocalDate(),
            selectedSlot = selection.slot,
            select = { slot ->
                pickerOpen = false
                actions.select(slot, true)
            },
            dismiss = { pickerOpen = false },
        )
    }
}

@Composable
private fun DepartureSlider(
    slot: Int,
    departureText: String,
    enabled: Boolean,
    actions: DepartureControlActions,
) {
    val label = stringResource(R.string.journey_adjust_departure)
    val earlier = stringResource(R.string.journey_departure_earlier)
    val later = stringResource(R.string.journey_departure_later)
    val range = departureSlotIndices.first.toFloat()..departureSlotIndices.last.toFloat()
    val slider = remember { SliderState(slot.toFloat(), departureSlotIndices.count() - 2, range) }
    // Follow the committed slot (picker, buttons, refresh, failed replay) without writing state during composition.
    LaunchedEffect(slider, slot) { slider.value = slot.toFloat() }
    Slider(
        state = slider,
        onValueChange = { actions.select(it.roundToInt(), false) },
        onValueChangeFinished = actions.finish,
        enabled = enabled,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = JourneyTouchTarget)
                .semantics {
                    contentDescription = label
                    stateDescription = departureText
                    if (enabled) {
                        setProgress { value ->
                            val target = value.roundToInt().coerceIn(departureSlotIndices)
                            if (target == slot) {
                                false
                            } else {
                                actions.select(target, true)
                                true
                            }
                        }
                        customActions =
                            buildList {
                                if (slot > departureSlotIndices.first) {
                                    add(
                                        CustomAccessibilityAction(earlier) {
                                            actions.select(slot - 1, true)
                                            true
                                        },
                                    )
                                }
                                if (slot < departureSlotIndices.last) {
                                    add(
                                        CustomAccessibilityAction(later) {
                                            actions.select(slot + 1, true)
                                            true
                                        },
                                    )
                                }
                            }
                    }
                },
    )
}

@Composable
private fun DepartureButtons(
    slot: Int,
    enabled: Boolean,
    actions: DepartureControlActions,
    openPicker: () -> Unit,
) {
    val colors = ButtonDefaults.outlinedButtonColors(disabledContentColor = SkwirlTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        OutlinedButton(
            shape = JourneyButtonShape,
            onClick = { actions.select(slot - 1, true) },
            modifier = Modifier.journeyButton(),
            enabled = enabled && slot > departureSlotIndices.first,
            colors = colors,
        ) {
            Text(stringResource(R.string.journey_departure_earlier))
        }
        OutlinedButton(
            shape = JourneyButtonShape,
            onClick = { actions.select(slot + 1, true) },
            modifier = Modifier.journeyButton(),
            enabled = enabled && slot < departureSlotIndices.last,
            colors = colors,
        ) {
            Text(stringResource(R.string.journey_departure_later))
        }
        TextButton(onClick = openPicker, modifier = Modifier.journeyButton(), enabled = enabled) {
            Text(stringResource(R.string.journey_departure_pick_slot))
        }
        TextButton(onClick = actions.refresh, modifier = Modifier.journeyButton(), enabled = enabled) {
            Text(stringResource(R.string.journey_departure_refresh))
        }
    }
}

/** "Tomorrow" or "Fri, Dec 11" for a time that is not today, else null. */
@Composable
internal fun departureDay(
    time: ZonedDateTime,
    today: LocalDate,
    format: JourneyRouteFormat,
): String? =
    when (time.toLocalDate()) {
        today -> null
        today.plusDays(1) -> stringResource(R.string.journey_day_tomorrow)
        else -> format.day(time)
    }

@Composable
internal fun departureControlTime(
    time: ZonedDateTime?,
    today: LocalDate,
    format: JourneyRouteFormat,
): String {
    if (time == null) return stringResource(R.string.journey_departure_time_unavailable)
    val clock = format.clock(time)
    return when (time.toLocalDate()) {
        today -> clock
        today.plusDays(1) -> stringResource(R.string.journey_departure_tomorrow, clock)
        else -> "${format.day(time)} $clock"
    }
}
