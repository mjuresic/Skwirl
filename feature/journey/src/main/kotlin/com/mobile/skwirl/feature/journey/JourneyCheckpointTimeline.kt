package com.mobile.skwirl.feature.journey

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import com.mobile.skwirl.core.designsystem.component.HazardBadge
import com.mobile.skwirl.core.designsystem.component.HazardLevel
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.HazardZone
import com.mobile.skwirl.core.domain.journey.JourneyCheckpointEvaluation
import com.mobile.skwirl.core.domain.journey.JourneyEvaluation
import java.time.Instant

internal fun LazyListScope.checkpointTimeline(
    state: PlanningState.Ready,
    draft: JourneyDraft,
    selectCheckpoint: (Long) -> Unit,
) {
    val evaluation = state.plan.initialEvaluation
    item(key = "timeline-heading") {
        Text(
            text = stringResource(R.string.journey_timeline),
            modifier = Modifier.semantics { heading() },
            style = SkwirlTheme.typography.headlineSmall,
        )
    }
    timelineZones(evaluation, draft, state.selectedCheckpointId, selectCheckpoint)
}

internal fun LazyListScope.timelineZones(
    evaluation: JourneyEvaluation,
    draft: JourneyDraft,
    selectedCheckpointId: Long?,
    selectCheckpoint: (Long) -> Unit,
) {
    var index = 0
    evaluation.zones.forEach { zone ->
        item(key = "zone-${zone.id}", contentType = "hazard-zone") { ZoneHeading(zone) }
        repeat(zone.evidence.size) {
            val checkpointIndex = index++
            val step = evaluation.checkpoints[checkpointIndex]
            item(key = step.checkpointId, contentType = "checkpoint") {
                val title = checkpointTitle(step, checkpointIndex, evaluation.checkpoints.lastIndex, draft)
                CheckpointRow(
                    step = step,
                    title = title,
                    evaluatedAt = evaluation.evaluatedAt,
                    isOrigin = checkpointIndex == 0,
                    selected = selectedCheckpointId == step.checkpointId,
                    select = { selectCheckpoint(step.checkpointId) },
                )
            }
        }
    }
}

@Composable
private fun ZoneHeading(zone: HazardZone) {
    val format = rememberRouteFormat()
    val title =
        stringResource(
            R.string.journey_zone_distance,
            format.distance(zone.startDistanceMeters),
            format.distance(zone.endDistanceMeters),
        )
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) { heading() },
        verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
    ) {
        Text(title, style = SkwirlTheme.typography.titleMedium)
        TimelineHazard(zone.severity, zone.missingFields.isNotEmpty())
    }
}

@Composable
private fun checkpointTitle(
    step: JourneyCheckpointEvaluation,
    index: Int,
    lastIndex: Int,
    draft: JourneyDraft,
): String {
    val leg = step.assessed.checkpoint.completedLegIndex
    val (label, name) =
        when {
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
    return if (name == null) label else stringResource(R.string.journey_named_checkpoint, label, name)
}

@Composable
private fun CheckpointRow(
    step: JourneyCheckpointEvaluation,
    title: String,
    evaluatedAt: Instant,
    selected: Boolean,
    select: () -> Unit,
    isOrigin: Boolean = false,
) {
    val checkpoint = step.assessed.checkpoint
    val assessment = step.assessed.assessment
    val format = rememberRouteFormat()
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .journeyButton()
                    .selectable(selected = selected, role = Role.RadioButton, onClick = select)
                    .padding(SkwirlTheme.spacing.space4),
            verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
        ) {
            Text(title, style = SkwirlTheme.typography.titleMedium)
            val etaLabel = if (isOrigin) R.string.journey_checkpoint_departure else R.string.journey_checkpoint_eta
            Text(stringResource(etaLabel, format.localTime(checkpoint.localArrival)))
            if (checkpoint.departure != checkpoint.arrival) {
                Text(stringResource(R.string.journey_checkpoint_departure, format.localTime(checkpoint.localDeparture)))
            }
            Text(stringResource(R.string.journey_checkpoint_distance, format.distance(checkpoint.position.distanceMeters)))
            TimelineHazard(assessment.severity, assessment.hasMissingData)
            if (selected) {
                // The selected semantics already convey this status.
                Text(
                    text = stringResource(R.string.journey_checkpoint_selected),
                    modifier = Modifier.clearAndSetSemantics {},
                    color = SkwirlTheme.colorScheme.primary,
                )
            }
            CheckpointWeather(step, evaluatedAt, format)
        }
    }
}

@Composable
private fun TimelineHazard(
    severity: Severity,
    dataMissing: Boolean,
) {
    val level = severity.level()
    val label = stringResource(level.labelRes)
    val spoken =
        stringResource(
            if (dataMissing && level != HazardLevel.UNKNOWN) {
                com.mobile.skwirl.core.designsystem.R.string.ds_hazard_spoken_data_missing
            } else {
                com.mobile.skwirl.core.designsystem.R.string.ds_hazard_spoken
            },
            label,
        )
    // Keep the risk phrase in the same merged text list as the ETA, distance and weather.
    Box(Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) }) {
        HazardBadge(level, dataMissing = dataMissing)
    }
}

@Composable
private fun CheckpointWeather(
    step: JourneyCheckpointEvaluation,
    evaluatedAt: Instant,
    format: JourneyRouteFormat,
) {
    val weather = step.weather
    if (weather == null) {
        Text(stringResource(R.string.journey_checkpoint_weather_unavailable))
    } else {
        CheckpointForecastDetails(step, weather, evaluatedAt, format)
    }
}

internal fun Severity.level(): HazardLevel =
    when (this) {
        Severity.LOW -> HazardLevel.LOW
        Severity.CAUTION -> HazardLevel.CAUTION
        Severity.HIGH -> HazardLevel.HIGH
        Severity.UNKNOWN -> HazardLevel.UNKNOWN
    }
