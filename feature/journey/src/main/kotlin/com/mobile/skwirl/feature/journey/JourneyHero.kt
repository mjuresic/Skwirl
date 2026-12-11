package com.mobile.skwirl.feature.journey

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mobile.skwirl.core.designsystem.component.AtmosphereBackground
import com.mobile.skwirl.core.designsystem.component.MascotPose
import com.mobile.skwirl.core.designsystem.component.MascotRemark
import com.mobile.skwirl.core.designsystem.component.SKWIRL_MASCOT_ASPECT
import com.mobile.skwirl.core.designsystem.component.SkwirlMascot
import com.mobile.skwirl.core.designsystem.component.rememberSkwirlMascotEntrance
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.icon.WeatherIconType
import com.mobile.skwirl.core.designsystem.theme.Atmosphere
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.feature.journey.checkpoints.labelRes
import com.mobile.skwirl.feature.journey.departure.departureControlTime
import com.mobile.skwirl.feature.journey.planner.journeyButton
import com.mobile.skwirl.feature.journey.planner.labelRes
import com.mobile.skwirl.feature.journey.route.rememberRouteFormat
import com.mobile.skwirl.feature.journey.trips.SaveTripPill
import java.time.Duration
import java.time.Instant

internal val JourneySheetCorner = 28.dp
private val MascotFooting = 6.dp
private val ArrivalStyleSize = 88.sp

/**
 * The Weather-style top of Journey: the trip's sky (the worst stretch, or the destination at arrival), the arrival time
 * as the hero numeral and the mascot standing on the sheet with a line about the drive (V-006).
 */
@Composable
internal fun JourneyHero(
    state: JourneyUiState,
    showMascot: Boolean,
    editing: Boolean,
    toggleEditing: () -> Unit,
    now: Instant,
    modifier: Modifier = Modifier,
    tripSaved: Boolean? = null,
    toggleSaved: () -> Unit = {},
    onSettings: (() -> Unit)? = null,
    openSavedTrips: (() -> Unit)? = null,
    newTrip: (() -> Unit)? = null,
) {
    val ready = state.planning as? PlanningState.Ready
    val mood = remember(ready?.evaluation) { ready?.evaluation?.mood() }
    val spacing = SkwirlTheme.spacing
    val mascotHeight = SkwirlTheme.sizes.mascotHero
    val endInset = if (showMascot) mascotHeight * SKWIRL_MASCOT_ASPECT + spacing.space2 else 0.dp
    AtmosphereBackground(
        atmosphere = Atmosphere.of(mood?.sky ?: WeatherIconType.PARTLY_CLOUDY),
        daypart = mood?.daypart ?: Daypart.DAY,
        modifier = modifier.fillMaxWidth(),
        arrivalKey = ready?.plan,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .heightIn(min = if (showMascot) mascotHeight + JourneySheetCorner + spacing.space8 else 0.dp)
                    .padding(start = spacing.space4, end = spacing.space4, top = spacing.space4)
                    .padding(bottom = JourneySheetCorner + spacing.space4),
            verticalArrangement = Arrangement.spacedBy(spacing.space2),
        ) {
            HeroTitle(openSavedTrips, onSettings)
            if (ready == null) {
                Text(
                    text = stringResource(R.string.journey_hero_idle_title),
                    style = SkwirlTheme.typography.headlineMedium,
                    color = SkwirlTheme.colors.heroOn,
                )
                MascotRemark(stringResource(R.string.journey_remark_idle), Modifier.padding(end = endInset))
                if (newTrip != null) HeroPill(stringResource(R.string.journey_new_trip), newTrip, Modifier.padding(end = endInset))
            } else {
                ReadyHeroText(state, ready, now)
                if (mood != null) MascotRemark(remarkText(ready, mood), Modifier.padding(end = endInset))
                if (!ready.started) HeroPills(editing, toggleEditing, tripSaved, toggleSaved, newTrip, Modifier.padding(end = endInset))
            }
        }
        SheetEdge(Modifier.align(Alignment.BottomCenter))
        if (showMascot) {
            val progress = key(ready?.plan) { rememberSkwirlMascotEntrance(visible = true) }
            SkwirlMascot(
                pose = mood?.pose ?: MascotPose.WELCOME,
                height = mascotHeight,
                progress = progress,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = spacing.space4, bottom = JourneySheetCorner - MascotFooting),
            )
        }
    }
}

/**
 * "Journey" with its actions: saved trips (when there are any) and Settings (V-013), so the language can change without
 * going back to Weather. The buttons overlap the label's line instead of growing the header.
 */
@Composable
private fun HeroTitle(
    openSavedTrips: (() -> Unit)?,
    onSettings: (() -> Unit)?,
) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        Text(
            text = stringResource(R.string.journey_title),
            style = SkwirlTheme.typography.labelLarge,
            color = SkwirlTheme.colors.heroOnVariant,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            Modifier
                .align(Alignment.CenterEnd)
                .offset(x = SkwirlTheme.spacing.space3)
                .layout { measurable, constraints ->
                    // Keeps the 48 dp targets without pushing the hero down: the row is as tall as the label.
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, 0) { placeable.place(0, -placeable.height / 2) }
                },
        ) {
            if (openSavedTrips != null) HeroIconButton(R.drawable.journey_ic_bookmark, R.string.journey_saved_trips, openSavedTrips)
            if (onSettings != null) HeroIconButton(R.drawable.journey_ic_settings, R.string.journey_settings, onSettings)
        }
    }
}

@Composable
private fun HeroIconButton(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(contentColor = SkwirlTheme.colors.heroOn),
        modifier = Modifier.skwirlFocusRing(SkwirlTheme.colors.heroAccent),
    ) {
        Icon(painterResource(icon), contentDescription = stringResource(label))
    }
}

/** The sheet's rounded top, so the sky ends the way Weather's does. */
@Composable
private fun SheetEdge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(JourneySheetCorner)
            .background(SkwirlTheme.colors.sheet, RoundedCornerShape(topStart = JourneySheetCorner, topEnd = JourneySheetCorner)),
    )
}

/**
 * "Edit route", once the draft is a whole trip ([tripSaved] not null) "Save trip" (V-010), and "New trip". Like the
 * remark, the row keeps clear of the mascot and wraps instead of running under it.
 */
@Composable
private fun HeroPills(
    editing: Boolean,
    toggleEditing: () -> Unit,
    tripSaved: Boolean?,
    toggleSaved: () -> Unit,
    newTrip: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val spacing = SkwirlTheme.spacing
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.space2),
        verticalArrangement = Arrangement.spacedBy(spacing.space2),
    ) {
        HeroPill(stringResource(if (editing) R.string.journey_edit_done else R.string.journey_edit_route), toggleEditing)
        if (tripSaved != null) SaveTripPill(tripSaved, toggleSaved)
        if (newTrip != null) HeroPill(stringResource(R.string.journey_new_trip), newTrip)
    }
}

@Composable
private fun HeroPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.journeyButton(),
        colors =
            ButtonDefaults.textButtonColors(
                containerColor = SkwirlTheme.colors.heroOn.copy(alpha = PILL_ALPHA),
                contentColor = SkwirlTheme.colors.heroOn,
            ),
    ) {
        Text(text)
    }
}

@Composable
private fun ReadyHeroText(
    state: JourneyUiState,
    ready: PlanningState.Ready,
    now: Instant,
) {
    val format = rememberRouteFormat()
    val checkpoints = ready.evaluation.checkpoints
    val leave =
        checkpoints
            .first()
            .assessed.checkpoint.localDeparture
    val arrive =
        checkpoints
            .last()
            .assessed.checkpoint.localArrival
    val origin = state.draft.origin?.name
    val destination = state.draft.destination?.name
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        if (origin != null && destination != null) {
            Text(
                text = stringResource(R.string.journey_hero_route, origin, destination),
                style = SkwirlTheme.typography.titleLarge,
                color = SkwirlTheme.colors.heroOn,
            )
        }
        val today = now.atZone(arrive.zone).toLocalDate()
        Text(
            text =
                if (arrive.toLocalDate() == today) {
                    stringResource(R.string.journey_hero_arrive)
                } else {
                    stringResource(R.string.journey_hero_arrive_on, format.day(arrive))
                },
            style = SkwirlTheme.typography.labelLarge,
            color = SkwirlTheme.colors.heroOnVariant,
        )
        val drive = format.duration(Duration.between(leave, arrive).roundedToMinutes())
        Text(
            text = format.clock(arrive),
            style = SkwirlTheme.textStyles.heroNumeral.copy(fontSize = ArrivalStyleSize, lineHeight = ArrivalStyleSize),
            color = SkwirlTheme.colors.heroOn,
        )
        Text(
            text =
                if (leave.toLocalDate() == today.plusDays(1)) {
                    stringResource(R.string.journey_hero_leave_tomorrow, format.clock(leave), drive)
                } else {
                    stringResource(R.string.journey_hero_leave, departureControlTime(leave, today, format), drive)
                },
            style = SkwirlTheme.textStyles.heroCondition,
            color = SkwirlTheme.colors.heroOn,
        )
    }
}

@Composable
private fun remarkText(
    ready: PlanningState.Ready,
    mood: JourneyMood,
): String {
    if (ready.started) return stringResource(R.string.journey_remark_started)
    val format = rememberRouteFormat()
    return when (val remark = mood.remark) {
        JourneyRemark.Clear -> {
            stringResource(R.string.journey_remark_clear)
        }

        JourneyRemark.Unknown -> {
            stringResource(R.string.journey_remark_unknown)
        }

        is JourneyRemark.Hazard -> {
            stringResource(
                if (remark.severity == Severity.HIGH) R.string.journey_remark_high else R.string.journey_remark_caution,
                stringResource(remark.kind.labelRes()),
                format.clock(remark.at),
            )
        }
    }
}

internal fun Duration.roundedToMinutes(): Duration = Duration.ofMinutes((toSeconds() + SECONDS_HALF_MINUTE) / SECONDS_PER_MINUTE_LONG)

private const val SECONDS_HALF_MINUTE = 30L
private const val SECONDS_PER_MINUTE_LONG = 60L
internal const val PILL_ALPHA = 0.16f
