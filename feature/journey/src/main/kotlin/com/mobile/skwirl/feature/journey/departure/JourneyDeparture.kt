package com.mobile.skwirl.feature.journey.departure

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.journey.JourneyActions
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.journeyLocale
import com.mobile.skwirl.feature.journey.planner.FieldError
import com.mobile.skwirl.feature.journey.planner.JourneyButtonShape
import com.mobile.skwirl.feature.journey.planner.journeyButton
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun DepartureField(
    departure: Instant?,
    zone: ZoneId?,
    actions: JourneyActions,
) {
    var selection by remember(zone) { mutableStateOf<ZonedDateTime?>(null) }
    var invalidTime by remember(zone) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        Text(stringResource(R.string.journey_departure, departureLabel(departure, zone)), style = SkwirlTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
            OutlinedButton(
                shape = JourneyButtonShape,
                onClick = {
                    selection = zone?.let { (departure ?: actions.now()).atZone(it) }
                    invalidTime = false
                },
                modifier = Modifier.journeyButton(),
                enabled = zone != null,
                colors = ButtonDefaults.outlinedButtonColors(disabledContentColor = SkwirlTheme.colorScheme.onSurfaceVariant),
            ) {
                Text(stringResource(R.string.journey_set_departure))
            }
            if (departure != null) {
                TextButton(
                    onClick = {
                        invalidTime = false
                        actions.departure(null)
                    },
                    modifier = Modifier.journeyButton(),
                ) {
                    Text(stringResource(R.string.journey_reset_departure))
                }
            }
        }
        if (zone == null) {
            Text(
                stringResource(R.string.journey_departure_needs_origin),
                style = SkwirlTheme.typography.bodyMedium,
                color = SkwirlTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (invalidTime) FieldError(stringResource(R.string.journey_departure_gap))
    }
    selection?.let { initial ->
        DepartureDialogs(
            initial = initial,
            onSelect = { instant ->
                invalidTime = instant == null
                if (instant != null) actions.departure(instant)
                selection = null
            },
            onDismiss = { selection = null },
        )
    }
}

@Composable
private fun departureLabel(
    departure: Instant?,
    zone: ZoneId?,
): String =
    if (departure != null && zone != null) {
        DateTimeFormatter
            .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(journeyLocale())
            .format(departure.atZone(zone))
    } else {
        stringResource(R.string.journey_leave_now)
    }

@Composable
internal fun DepartureDialogs(
    initial: ZonedDateTime,
    onSelect: (Instant?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedDate by remember(initial) { mutableStateOf<LocalDate?>(null) }
    val date = selectedDate
    if (date == null) {
        DepartureDateDialog(initial.toLocalDate(), onSelect = { selectedDate = it }, onDismiss = onDismiss)
    } else {
        DepartureTimeDialog(
            time = initial.toLocalTime(),
            onSelect = { time ->
                val local = date.atTime(time)
                val offsets = initial.zone.rules.getValidOffsets(local)
                val offset = offsets.firstOrNull { it == initial.offset } ?: offsets.firstOrNull()
                onSelect(offset?.let(local::toInstant))
            },
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun DepartureDateDialog(
    date: LocalDate,
    onSelect: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val select by rememberUpdatedState(onSelect)
    val dismiss by rememberUpdatedState(onDismiss)
    DisposableEffect(context, date) {
        val dialog =
            DatePickerDialog(
                context,
                { _, year, month, day -> select(LocalDate.of(year, month + 1, day)) },
                date.year,
                date.monthValue - 1,
                date.dayOfMonth,
            )
        dialog.setOnCancelListener { dismiss() }
        dialog.show()
        onDispose { dialog.dismiss() }
    }
}

@Composable
private fun DepartureTimeDialog(
    time: LocalTime,
    onSelect: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val select by rememberUpdatedState(onSelect)
    val dismiss by rememberUpdatedState(onDismiss)
    DisposableEffect(context, time) {
        val dialog =
            TimePickerDialog(
                context,
                { _, hour, minute -> select(LocalTime.of(hour, minute)) },
                time.hour,
                time.minute,
                DateFormat.is24HourFormat(context),
            )
        dialog.setOnCancelListener { dismiss() }
        dialog.show()
        onDispose { dialog.dismiss() }
    }
}
