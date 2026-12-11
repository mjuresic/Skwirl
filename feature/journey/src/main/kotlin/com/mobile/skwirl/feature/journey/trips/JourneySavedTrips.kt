package com.mobile.skwirl.feature.journey.trips

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.SavedJourney
import com.mobile.skwirl.core.domain.journey.SavedJourneyStop
import com.mobile.skwirl.feature.journey.JourneyCard
import com.mobile.skwirl.feature.journey.PILL_ALPHA
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.SavedTripActions
import com.mobile.skwirl.feature.journey.TripNotice
import com.mobile.skwirl.feature.journey.planner.JourneyDraft
import com.mobile.skwirl.feature.journey.planner.JourneyTouchTarget
import com.mobile.skwirl.feature.journey.planner.stopMinutes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.time.Duration

private val PillShape = RoundedCornerShape(percent = 50)

/** The drafted trip as it would be saved, or null while a place or a stop time is missing or invalid (V-010). */
internal fun JourneyDraft.savedTrip(): SavedJourney? {
    val start = origin
    val end = destination
    val savedStops =
        stops.mapNotNull { stop ->
            val minutes = stopMinutes(stop.minutes)
            if (stop.place == null || minutes == null) null else SavedJourneyStop(stop.place, Duration.ofMinutes(minutes))
        }
    return if (start == null || end == null || savedStops.size != stops.size) null else SavedJourney(start, savedStops, end)
}

/**
 * The hero's save toggle, next to "Edit route". Its label shows the state and is also its accessible name, so TalkBack
 * hears the words on screen as a checkbox. Pressing it on a saved trip removes it, with Undo.
 */
@Composable
internal fun SaveTripPill(
    saved: Boolean,
    toggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SkwirlTheme.colors
    Row(
        modifier =
            modifier
                .heightIn(min = JourneyTouchTarget)
                .clip(PillShape)
                .background(colors.heroOn.copy(alpha = PILL_ALPHA))
                .toggleable(value = saved, role = Role.Checkbox, onValueChange = { toggle() })
                .skwirlFocusRing(SkwirlTheme.colorScheme.primary)
                .padding(horizontal = SkwirlTheme.spacing.space3),
        horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(if (saved) R.drawable.journey_ic_bookmark_filled else R.drawable.journey_ic_bookmark),
            contentDescription = null,
            tint = colors.heroOn,
            modifier = Modifier.size(SkwirlTheme.sizes.iconInline),
        )
        Text(
            text = stringResource(if (saved) R.string.journey_trip_saved else R.string.journey_save_trip),
            style = SkwirlTheme.typography.labelLarge,
            color = colors.heroOn,
        )
    }
}

/** Saved trips above the empty planner: one tap fills the places and stop times and plans the trip from now. */
@Composable
internal fun SavedTripsCard(
    trips: List<SavedJourney>,
    open: (SavedJourney) -> Unit,
    remove: (SavedJourney) -> Unit,
    modifier: Modifier = Modifier,
) {
    JourneyCard(modifier) {
        Text(
            text = stringResource(R.string.journey_saved_trips),
            style = SkwirlTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Column {
            trips.forEach { trip -> key(trip.key) { SavedTripRow(trip, open, remove) } }
        }
    }
}

/** Saved trips from the hero's bookmark, so they stay one tap away after a trip is planned. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SavedTripsSheet(
    trips: List<SavedJourney>,
    actions: SavedTripActions,
    dismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = SkwirlTheme.colors.sheet) {
        SavedTripsCard(
            trips = trips,
            open = {
                dismiss()
                actions.open(it)
            },
            remove = actions.remove,
            modifier = Modifier.padding(horizontal = SkwirlTheme.spacing.space4).padding(bottom = SkwirlTheme.spacing.space4),
        )
    }
}

@Composable
private fun SavedTripRow(
    trip: SavedJourney,
    open: (SavedJourney) -> Unit,
    remove: (SavedJourney) -> Unit,
) {
    val spacing = SkwirlTheme.spacing
    val route = stringResource(R.string.journey_hero_route, trip.origin.name, trip.destination.name)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = JourneyTouchTarget)
                    .clip(RoundedCornerShape(spacing.space3))
                    .clickable(onClickLabel = stringResource(R.string.journey_saved_trip_plan), role = Role.Button) { open(trip) }
                    .skwirlFocusRing(SkwirlTheme.colorScheme.primary)
                    .padding(vertical = spacing.space2),
            horizontalArrangement = Arrangement.spacedBy(spacing.space3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.journey_ic_bookmark_filled),
                contentDescription = null,
                tint = SkwirlTheme.colorScheme.primary,
                modifier = Modifier.size(SkwirlTheme.sizes.iconInline),
            )
            Column {
                Text(route, style = SkwirlTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (trip.stops.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.journey_saved_trip_via, trip.stops.joinToString { it.place.name }),
                        style = SkwirlTheme.typography.bodyMedium,
                        color = SkwirlTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        IconButton(
            onClick = { remove(trip) },
            modifier = Modifier.skwirlFocusRing(SkwirlTheme.colorScheme.primary),
        ) {
            Icon(
                painter = painterResource(R.drawable.journey_ic_close),
                contentDescription = stringResource(R.string.journey_saved_trip_remove, route),
                tint = SkwirlTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Shows saved-trip notices: a short "Trip saved", "Removed …" with Undo until dismissed, and write failures. */
@Composable
internal fun TripNoticeEffect(
    notices: Flow<TripNotice>,
    snackbars: SnackbarHostState,
    undo: (SavedJourney, Int) -> Unit,
) {
    val resources = LocalResources.current
    val currentUndo by rememberUpdatedState(undo)
    LaunchedEffect(notices, snackbars, resources) {
        notices.collect { notice ->
            // One at a time: a new notice replaces the one on screen, without waiting for it.
            snackbars.currentSnackbarData?.dismiss()
            launch {
                when (notice) {
                    TripNotice.Saved -> {
                        snackbars.showSnackbar(resources.getString(R.string.journey_trip_saved_notice))
                    }

                    TripNotice.WriteFailed -> {
                        snackbars.showSnackbar(resources.getString(R.string.journey_trips_write_failed), withDismissAction = true)
                    }

                    is TripNotice.Removed -> {
                        val route = resources.getString(R.string.journey_hero_route, notice.trip.origin.name, notice.trip.destination.name)
                        val result =
                            snackbars.showSnackbar(
                                message = resources.getString(R.string.journey_trip_removed, route),
                                actionLabel = resources.getString(R.string.journey_undo),
                                withDismissAction = true,
                                duration = SnackbarDuration.Indefinite,
                            )
                        if (result == SnackbarResult.ActionPerformed) currentUndo(notice.trip, notice.index)
                    }
                }
            }
        }
    }
}
