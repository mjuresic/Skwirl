package com.mobile.skwirl.feature.journey.planner

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.feature.journey.JourneyActions
import com.mobile.skwirl.feature.journey.JourneyUiState
import com.mobile.skwirl.feature.journey.PlanningState
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.departure.DepartureField
import com.mobile.skwirl.feature.journey.validationMessage

internal val JourneyTouchTarget = 48.dp

@Composable
internal fun JourneyForm(
    state: JourneyUiState,
    actions: JourneyActions,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val bringIntoView = remember { BringIntoViewRequester() }
    val validation = FormValidation(state.validation?.issue, focusRequester, bringIntoView)
    LaunchedEffect(state.validation) {
        if (state.validation != null && !focusRequester.requestFocus()) bringIntoView.bringIntoView()
    }

    val spacing = SkwirlTheme.spacing
    val draft = state.draft
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.space3)) {
        PlaceField(PlaceSlot.Origin, draft.origin, validation, actions.choosePlace)
        draft.stops.forEachIndexed { index, stop ->
            key(stop.id) {
                StopField(
                    stop,
                    index = index,
                    lastIndex = draft.stops.lastIndex,
                    validation = validation,
                    actions = actions,
                )
            }
        }
        TextButton(
            onClick = actions.addStop,
            modifier = Modifier.journeyButton(),
            enabled = draft.stops.size < MAX_STOPS,
            colors = ButtonDefaults.textButtonColors(disabledContentColor = SkwirlTheme.colorScheme.onSurfaceVariant),
        ) {
            Text(stringResource(R.string.journey_add_stop))
        }
        if (draft.stops.size == MAX_STOPS) {
            Text(pluralStringResource(R.plurals.journey_stop_limit, MAX_STOPS, MAX_STOPS), style = SkwirlTheme.typography.bodyMedium)
        }
        PlaceField(PlaceSlot.Destination, draft.destination, validation, actions.choosePlace)
        DepartureField(draft.departure, draft.origin?.timeZone, actions)
        Button(
            onClick = actions.plan,
            modifier = Modifier.fillMaxWidth().journeyButton(),
            enabled = state.planning != PlanningState.Loading,
            colors = ButtonDefaults.buttonColors(disabledContentColor = SkwirlTheme.colorScheme.onSurfaceVariant),
        ) {
            Text(stringResource(R.string.journey_plan))
        }
        TextButton(onClick = actions.usePreset, modifier = Modifier.journeyButton()) {
            Text(stringResource(R.string.journey_demo_preset))
        }
    }
}

@Composable
private fun PlaceField(
    slot: PlaceSlot,
    place: Place?,
    validation: FormValidation,
    onChoose: (PlaceSlot) -> Unit,
    stopNumber: Int = 0,
) {
    val target = InputTarget.PlaceField(slot)
    val issue = validation.problemFor(target)
    val label = stringResource(slot.labelRes(), stopNumber)
    Column {
        OutlinedButton(
            shape = JourneyButtonShape,
            onClick = { onChoose(slot) },
            modifier = with(validation) { Modifier.fillMaxWidth().focusFor(target).journeyButton() },
        ) {
            val placeText = place?.let { placeLabel(it) } ?: stringResource(R.string.journey_choose_place)
            Text(stringResource(R.string.journey_place_field, label, placeText))
        }
        issue?.let { FieldError(validationMessage(it)) }
    }
}

@Composable
private fun StopField(
    stop: StopDraft,
    index: Int,
    lastIndex: Int,
    validation: FormValidation,
    actions: JourneyActions,
) {
    val spacing = SkwirlTheme.spacing
    val stopNumber = index + 1
    val durationTarget = InputTarget.DurationField(stop.id)
    val issue = validation.problemFor(durationTarget)
    Column(verticalArrangement = Arrangement.spacedBy(spacing.space2)) {
        HorizontalDivider()
        Text(
            text = stringResource(R.string.journey_stop, stopNumber),
            modifier = Modifier.semantics { heading() },
            style = SkwirlTheme.typography.titleMedium,
        )
        PlaceField(PlaceSlot.Stop(stop.id), stop.place, validation, actions.choosePlace, stopNumber)
        StopActions(stop.id, stopNumber, index > 0, index < lastIndex, actions)
        OutlinedTextField(
            value = stop.minutes,
            onValueChange = { actions.setMinutes(stop.id, it) },
            modifier = with(validation) { Modifier.fillMaxWidth().focusFor(durationTarget) },
            label = { Text(stringResource(R.string.journey_stop_duration, stopNumber)) },
            isError = issue != null,
            supportingText = issue?.let { { FieldError(validationMessage(it)) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            singleLine = true,
        )
    }
}

@Composable
private fun StopActions(
    id: Int,
    stopNumber: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    actions: JourneyActions,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        TextButton(
            onClick = { actions.moveStop(id, true) },
            modifier = Modifier.journeyButton(),
            enabled = canMoveUp,
            colors = ButtonDefaults.textButtonColors(disabledContentColor = SkwirlTheme.colorScheme.onSurfaceVariant),
        ) {
            Text(stringResource(R.string.journey_move_up, stopNumber))
        }
        TextButton(
            onClick = { actions.moveStop(id, false) },
            modifier = Modifier.journeyButton(),
            enabled = canMoveDown,
            colors = ButtonDefaults.textButtonColors(disabledContentColor = SkwirlTheme.colorScheme.onSurfaceVariant),
        ) {
            Text(stringResource(R.string.journey_move_down, stopNumber))
        }
        TextButton(onClick = { actions.removeStop(id) }, modifier = Modifier.journeyButton()) {
            Text(stringResource(R.string.journey_remove_stop, stopNumber))
        }
    }
}

@Composable
internal fun FieldError(message: String) {
    Text(
        text = message,
        modifier = Modifier.padding(vertical = SkwirlTheme.spacing.space1).semantics { liveRegion = LiveRegionMode.Polite },
        color = SkwirlTheme.colorScheme.error,
        style = SkwirlTheme.typography.bodyMedium,
    )
}

/**
 * Journey's outlined and tonal buttons hold place names and times: one line looks fully rounded, as Material's default,
 * but at large text sizes their two or three lines keep clear of the corners instead of running into a 50 % curve.
 */
internal val JourneyButtonShape = RoundedCornerShape(JourneyTouchTarget / 2)

@Composable
internal fun Modifier.journeyButton(): Modifier = heightIn(min = JourneyTouchTarget).skwirlFocusRing(SkwirlTheme.colorScheme.primary)

@StringRes
internal fun PlaceSlot.labelRes(): Int =
    when (this) {
        PlaceSlot.Origin -> R.string.journey_origin
        PlaceSlot.Destination -> R.string.journey_destination
        is PlaceSlot.Stop -> R.string.journey_stop
    }

private class FormValidation(
    private val issue: InputIssue?,
    private val requester: FocusRequester,
    private val bringIntoView: BringIntoViewRequester,
) {
    fun problemFor(target: InputTarget): InputProblem? = issue?.takeIf { it.target == target }?.problem

    fun Modifier.focusFor(target: InputTarget): Modifier =
        if (issue?.target == target) focusRequester(requester).bringIntoViewRequester(bringIntoView) else this
}
