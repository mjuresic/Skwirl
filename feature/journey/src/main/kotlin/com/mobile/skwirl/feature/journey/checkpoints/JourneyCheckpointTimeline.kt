package com.mobile.skwirl.feature.journey.checkpoints

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.component.HazardBadge
import com.mobile.skwirl.core.designsystem.component.HazardIcon
import com.mobile.skwirl.core.designsystem.component.HazardLevel
import com.mobile.skwirl.core.designsystem.component.SectionHeader
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.icon.WeatherIcon
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.JourneyCheckpointEvaluation
import com.mobile.skwirl.core.domain.journey.JourneyEvaluation
import com.mobile.skwirl.feature.journey.JourneyCard
import com.mobile.skwirl.feature.journey.JourneyIconLine
import com.mobile.skwirl.feature.journey.JourneySheetMaxWidth
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.iconType
import com.mobile.skwirl.feature.journey.isDaylight
import com.mobile.skwirl.feature.journey.planner.JourneyDraft
import com.mobile.skwirl.feature.journey.planner.journeyButton
import com.mobile.skwirl.feature.journey.planner.labelRes
import com.mobile.skwirl.feature.journey.route.CheckpointRoadNotices
import com.mobile.skwirl.feature.journey.route.RoadStatus
import com.mobile.skwirl.feature.journey.route.RoadsideNames
import com.mobile.skwirl.feature.journey.route.isPlace
import com.mobile.skwirl.feature.journey.route.near
import com.mobile.skwirl.feature.journey.route.rememberRouteFormat

internal const val ALONG_THE_WAY_KEY = "along-the-way"
internal const val CHECKPOINT_DETAIL_KEY = "checkpoint-detail"
internal const val ALONG_THE_WAY_TAG = "along-the-way-strip"

/** At 100 % text; the chip widens with the text size so a time such as "3:21 AM" stays on one line. */
private val ChipWidth = 92.dp
private val ChipIcon = 32.dp

/**
 * "Along the way" (V-008): a horizontal strip of checkpoints (time, sky, temperature and risk at a glance), one of them
 * selected; the card under it explains the selected checkpoint. The map dots select the same checkpoint.
 */
@Composable
internal fun AlongTheWay(
    evaluation: JourneyEvaluation,
    draft: JourneyDraft,
    selectedCheckpointId: Long?,
    select: (Long) -> Unit,
    modifier: Modifier = Modifier,
    roadside: RoadsideNames = RoadsideNames.None,
) {
    val checkpoints = evaluation.checkpoints
    val selectedIndex = checkpoints.indexOfFirst { it.checkpointId == selectedCheckpointId }.coerceAtLeast(0)
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        val visible = listState.layoutInfo.visibleItemsInfo
        val fullyVisible =
            visible.any {
                it.index == selectedIndex && it.offset >= 0 && it.offset + it.size <= listState.layoutInfo.viewportEndOffset
            }
        if (visible.isNotEmpty() && !fullyVisible) listState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
    }
    val spacing = SkwirlTheme.spacing
    Column(modifier.widthIn(max = JourneySheetMaxWidth).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.space3)) {
        SectionHeader(stringResource(R.string.journey_timeline), Modifier.padding(horizontal = spacing.space4))
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth().testTag(ALONG_THE_WAY_TAG).selectableGroup(),
            contentPadding = PaddingValues(horizontal = spacing.space4),
            horizontalArrangement = Arrangement.spacedBy(spacing.space2),
        ) {
            itemsIndexed(checkpoints, key = { _, step -> step.checkpointId }) { index, step ->
                CheckpointChip(
                    step = step,
                    label = checkpointShortLabel(step, index, checkpoints.lastIndex, draft, roadside),
                    title = checkpointTitle(step, index, checkpoints.lastIndex, draft, roadside),
                    selected = index == selectedIndex,
                    select = { select(step.checkpointId) },
                )
            }
        }
    }
}

@Composable
private fun CheckpointChip(
    step: JourneyCheckpointEvaluation,
    label: String,
    title: String,
    selected: Boolean,
    select: () -> Unit,
) {
    val format = rememberRouteFormat()
    val checkpoint = step.assessed.checkpoint
    val assessment = step.assessed.assessment
    val weather = step.weather?.weather
    val temperature = weather?.temperature?.let { format.temperatureShort(it.value) }
    val spokenTemperature = weather?.temperature?.let { format.temperature(it.value) }
    val condition = stringResource(weather?.condition?.category.labelRes())
    val clock = format.clock(checkpoint.localArrival)
    val risk = hazardSpoken(assessment.severity, assessment.hasMissingData)
    val description = listOfNotNull(title, clock, condition, spokenTemperature, risk).joinToString(", ")
    val point = checkpoint.position.point
    val daypart = if (isDaylight(point.latitude, point.longitude, checkpoint.arrival)) Daypart.DAY else Daypart.NIGHT
    val colors = SkwirlTheme.colorScheme
    Surface(
        shape = SkwirlTheme.shapes.largeIncreased,
        color = if (selected) colors.secondaryContainer else SkwirlTheme.colors.tile,
        contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface,
        border = if (selected) BorderStroke(2.dp, colors.primary) else null,
        modifier =
            Modifier
                .width(ChipWidth * LocalDensity.current.fontScale.coerceAtLeast(1f))
                .selectable(selected = selected, role = Role.RadioButton, onClick = select)
                .journeyButton()
                .semantics { contentDescription = description },
    ) {
        Column(
            modifier =
                Modifier
                    .clearAndSetSemantics {}
                    .padding(vertical = SkwirlTheme.spacing.space3, horizontal = SkwirlTheme.spacing.space2),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space1),
        ) {
            Text(label, style = SkwirlTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(clock, style = SkwirlTheme.typography.titleMedium)
            WeatherIcon(weather?.condition?.category.iconType(), Modifier.size(ChipIcon), daypart = daypart)
            Text(temperature ?: "–", style = SkwirlTheme.typography.titleLarge)
            HazardIcon(assessment.severity.level())
        }
    }
}

/** The selected checkpoint explained: where and when, the risk, the sky and why. */
@Composable
internal fun CheckpointDetail(
    evaluation: JourneyEvaluation,
    draft: JourneyDraft,
    selectedCheckpointId: Long?,
    modifier: Modifier = Modifier,
    roadside: RoadsideNames = RoadsideNames.None,
    road: RoadStatus? = null,
) {
    val checkpoints = evaluation.checkpoints
    val index = checkpoints.indexOfFirst { it.checkpointId == selectedCheckpointId }.coerceAtLeast(0)
    val step = checkpoints[index]
    val checkpoint = step.assessed.checkpoint
    val assessment = step.assessed.assessment
    val format = rememberRouteFormat()
    val title = checkpointTitle(step, index, checkpoints.lastIndex, draft, roadside)
    JourneyCard(modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = SkwirlTheme.typography.titleMedium)
                if (index != 0) {
                    Text(
                        format.distance(checkpoint.position.distanceMeters),
                        style = SkwirlTheme.typography.bodySmall,
                        color = SkwirlTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TimelineHazard(assessment.severity, assessment.hasMissingData)
        }
        val etaLabel = if (index == 0) R.string.journey_checkpoint_departure else R.string.journey_checkpoint_eta
        JourneyIconLine(SkwirlIcons.Clock, stringResource(etaLabel, format.clock(checkpoint.localArrival)))
        if (index != 0 && checkpoint.departure != checkpoint.arrival) {
            JourneyIconLine(
                SkwirlIcons.Clock,
                stringResource(R.string.journey_checkpoint_departure, format.clock(checkpoint.localDeparture)),
            )
        }
        val weather = step.weather
        if (weather == null) {
            Text(stringResource(R.string.journey_checkpoint_weather_unavailable), style = SkwirlTheme.typography.bodyMedium)
        } else {
            CheckpointForecastDetails(step, weather, evaluation.evaluatedAt, format)
        }
        road?.let { CheckpointRoadNotices(it.near(evaluation, index), roadside, format) }
    }
}

/** "Origin · Krk", "Stop 1 · Rijeka", and between places "A6 · near Delnice", else "Checkpoint 5". */
@Composable
internal fun checkpointTitle(
    step: JourneyCheckpointEvaluation,
    index: Int,
    lastIndex: Int,
    draft: JourneyDraft,
    roadside: RoadsideNames = RoadsideNames.None,
): String {
    val (label, name) = checkpointParts(step, index, lastIndex, draft)
    if (!isPlace(step, index, lastIndex)) {
        val near = roadside.town(step)?.let { stringResource(R.string.journey_near_town, it) }
        val seen = listOfNotNull(roadside.road(step), near)
        if (seen.isNotEmpty()) return seen.joinToString(" · ")
    }
    return if (name == null) label else stringResource(R.string.journey_named_checkpoint, label, name)
}

/** Map labels per checkpoint: "Rijeka 9°" for origin, stops and destination, "11°" elsewhere, "" with no data. */
@Composable
internal fun mapLabels(
    evaluation: JourneyEvaluation,
    draft: JourneyDraft,
): List<String> {
    val format = rememberRouteFormat()
    val lastIndex = evaluation.checkpoints.lastIndex
    return evaluation.checkpoints.mapIndexed { index, step ->
        val name = checkpointParts(step, index, lastIndex, draft).second?.substringBefore(',')
        val temperature =
            step.weather
                ?.weather
                ?.temperature
                ?.let { format.temperatureShort(it.value) }
        listOfNotNull(name, temperature).joinToString(" ")
    }
}

/** The place name when there is one ("Krk"); between places the town, the road or the distance; else the role. */
@Composable
private fun checkpointShortLabel(
    step: JourneyCheckpointEvaluation,
    index: Int,
    lastIndex: Int,
    draft: JourneyDraft,
    roadside: RoadsideNames,
): String {
    val (label, name) = checkpointParts(step, index, lastIndex, draft)
    return name ?: if (isPlace(step, index, lastIndex)) {
        label
    } else {
        roadside.town(step)
            ?: roadside.road(step)
            ?: rememberRouteFormat().distanceShort(step.assessed.checkpoint.position.distanceMeters)
    }
}

@Composable
private fun checkpointParts(
    step: JourneyCheckpointEvaluation,
    index: Int,
    lastIndex: Int,
    draft: JourneyDraft,
): Pair<String, String?> {
    val leg = step.assessed.checkpoint.completedLegIndex
    return when {
        index == 0 -> {
            stringResource(R.string.journey_origin) to draft.origin?.name
        }

        index == lastIndex -> {
            stringResource(R.string.journey_destination) to draft.destination?.name
        }

        leg != null -> {
            stringResource(R.string.journey_stop, leg + 1) to
                draft.stops
                    .getOrNull(leg)
                    ?.place
                    ?.name
        }

        else -> {
            stringResource(R.string.journey_checkpoint_number, index + 1) to null
        }
    }
}

@Composable
private fun hazardSpoken(
    severity: Severity,
    dataMissing: Boolean,
): String {
    val level = severity.level()
    return stringResource(
        if (dataMissing && level != HazardLevel.UNKNOWN) {
            com.mobile.skwirl.core.designsystem.R.string.ds_hazard_spoken_data_missing
        } else {
            com.mobile.skwirl.core.designsystem.R.string.ds_hazard_spoken
        },
        stringResource(level.labelRes),
    )
}

@Composable
private fun TimelineHazard(
    severity: Severity,
    dataMissing: Boolean,
) {
    val spoken = hazardSpoken(severity, dataMissing)
    // Keep the risk phrase in the same merged text list as the ETA, distance and weather.
    Box(Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) }) {
        HazardBadge(severity.level(), dataMissing = dataMissing)
    }
}

internal fun Severity.level(): HazardLevel =
    when (this) {
        Severity.LOW -> HazardLevel.LOW
        Severity.CAUTION -> HazardLevel.CAUTION
        Severity.HIGH -> HazardLevel.HIGH
        Severity.UNKNOWN -> HazardLevel.UNKNOWN
    }
