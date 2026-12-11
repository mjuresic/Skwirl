package com.mobile.skwirl.feature.journey.departure

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.departureSlotIndices
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.planner.journeyButton
import com.mobile.skwirl.feature.journey.route.JourneyRouteFormat
import com.mobile.skwirl.feature.journey.route.rememberRouteFormat
import java.time.LocalDate
import java.time.ZonedDateTime

@Composable
internal fun DepartureSlotPicker(
    anchor: ZonedDateTime,
    today: LocalDate,
    selectedSlot: Int,
    select: (Int) -> Unit,
    dismiss: () -> Unit,
    format: JourneyRouteFormat = rememberRouteFormat(),
) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(R.string.journey_departure_pick_slot)) },
        text = {
            LazyColumn(
                state = rememberLazyListState(initialFirstVisibleItemIndex = selectedSlot),
                modifier = Modifier.heightIn(max = 320.dp).selectableGroup(),
            ) {
                items(departureSlotIndices.toList(), key = { it }) { slot ->
                    val time = departureSlotLocalTime(anchor, slot)
                    DepartureSlotOption(departureControlTime(time, today, format), slot == selectedSlot, time != null) {
                        select(slot)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = dismiss, modifier = Modifier.journeyButton()) {
                Text(stringResource(R.string.journey_cancel))
            }
        },
    )
}

@Composable
private fun DepartureSlotOption(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    select: () -> Unit,
) {
    val spacing = SkwirlTheme.spacing
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .journeyButton()
                .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = select)
                .padding(spacing.space2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.space2),
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Text(label)
    }
}
