package com.mobile.skwirl.feature.journey.route

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.JourneyEvaluation
import com.mobile.skwirl.feature.journey.PlanningState
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.checkpoints.labelRes
import com.mobile.skwirl.feature.journey.checkpoints.level
import com.mobile.skwirl.feature.journey.departure.departureControlTime
import com.mobile.skwirl.feature.journey.messageRes
import com.mobile.skwirl.feature.journey.planner.labelRes
import java.time.ZonedDateTime

@Composable
internal fun RouteStatus(
    planning: PlanningState,
    modifier: Modifier = Modifier,
    showIdle: Boolean = false,
) {
    val message =
        when (planning) {
            PlanningState.Idle -> if (showIdle) R.string.journey_preview_empty else return
            PlanningState.Loading -> R.string.journey_planning
            is PlanningState.Failed -> planning.error.messageRes()
            is PlanningState.Ready -> return
        }
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .padding(SkwirlTheme.spacing.space4)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
        ) {
            Text(
                text = stringResource(message),
                color = if (planning is PlanningState.Failed) SkwirlTheme.colorScheme.error else SkwirlTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun DepartureControlStatus(
    ready: PlanningState.Ready,
    localNow: ZonedDateTime,
    format: JourneyRouteFormat,
) {
    val message =
        when {
            ready.refreshing -> {
                stringResource(R.string.journey_departure_refreshing)
            }

            ready.refreshError != null -> {
                stringResource(ready.refreshError.messageRes())
            }

            ready.departure.failed -> {
                stringResource(R.string.journey_departure_range)
            }

            else -> {
                ready.departure.announcement
                    ?.let { departureAnnouncement(it, localNow, format) }
                    .orEmpty()
            }
        }
    Text(
        text = message,
        // Stays composed so the next message is announced, but takes no room while silent.
        modifier =
            Modifier
                .then(
                    if (message.isEmpty()) Modifier.height(0.dp) else Modifier,
                ).semantics { liveRegion = LiveRegionMode.Polite },
        style = SkwirlTheme.typography.bodyMedium,
    )
}

@Composable
private fun departureAnnouncement(
    evaluation: JourneyEvaluation,
    localNow: ZonedDateTime,
    format: JourneyRouteFormat,
): String {
    val severity =
        remember(evaluation) {
            val severities = evaluation.zones.map { it.severity }
            when {
                Severity.HIGH in severities -> Severity.HIGH
                Severity.CAUTION in severities -> Severity.CAUTION
                Severity.UNKNOWN in severities || severities.isEmpty() -> Severity.UNKNOWN
                else -> Severity.LOW
            }
        }
    val time = departureControlTime(evaluation.departure.atZone(localNow.zone), localNow.toLocalDate(), format)
    val riskLabel = stringResource(severity.level().labelRes)
    val partial = remember(evaluation) { evaluation.zones.any { it.missingFields.isNotEmpty() } }
    val risk =
        stringResource(
            if (partial && severity != Severity.UNKNOWN) {
                com.mobile.skwirl.core.designsystem.R.string.ds_hazard_spoken_data_missing
            } else {
                com.mobile.skwirl.core.designsystem.R.string.ds_hazard_spoken
            },
            riskLabel,
        )
    return stringResource(R.string.journey_departure_selected_risk, time, risk)
}
