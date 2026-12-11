package com.mobile.skwirl.feature.journey.route

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.component.HazardBadge
import com.mobile.skwirl.core.designsystem.component.StatTile
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.isLargeFont
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.JourneyEvaluation
import com.mobile.skwirl.core.domain.route.Route
import com.mobile.skwirl.core.domain.route.RouteSource
import com.mobile.skwirl.feature.journey.JourneyExpander
import com.mobile.skwirl.feature.journey.JourneyIconLine
import com.mobile.skwirl.feature.journey.PlanningState
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.checkpoints.RouteForecastStatus
import com.mobile.skwirl.feature.journey.checkpoints.forecastStatus
import com.mobile.skwirl.feature.journey.checkpoints.level
import com.mobile.skwirl.feature.journey.planner.journeyButton
import com.mobile.skwirl.feature.journey.rank
import com.mobile.skwirl.feature.journey.roundedToMinutes
import java.time.Duration
import java.time.Instant
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private const val PERCENT = 100

/**
 * The trip at a glance (V-007): the worst risk, how much of the drive is calm, the hazard strip along the route,
 * distance and driving time as tiles, only the notes that need attention, and Start.
 */
@Composable
internal fun RouteSummary(
    planning: PlanningState.Ready,
    setStarted: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onMapDraw: (() -> Unit)? = null,
) {
    val plan = planning.plan
    val route = plan.providedRoute.route
    val evaluation = planning.evaluation
    val schematic = remember(route, evaluation) { evaluation.toRouteSchematic(route.totalMeters) }
    val forecast = remember(evaluation) { evaluation.forecastStatus() }
    val worst = remember(evaluation) { evaluation.worstSeverity() }
    val calm = remember(evaluation, route) { evaluation.calmShare(route.totalMeters) }
    val format = rememberRouteFormat()
    val stops = plan.inputs.stops.fold(Duration.ZERO) { total, stop -> total.plus(stop.dwell) }
    val spacing = SkwirlTheme.spacing
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.space4)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.space3)) {
            Text(
                text = stringResource(R.string.journey_route_summary),
                modifier =
                    Modifier
                        .weight(1f)
                        .semantics {
                            heading()
                            liveRegion = LiveRegionMode.Polite
                        },
                style = SkwirlTheme.typography.titleLarge,
            )
            HazardBadge(worst.level(), dataMissing = evaluation.checkpoints.any { it.assessed.assessment.hasMissingData })
        }
        if (calm != null) {
            Text(stringResource(R.string.journey_calm_share, calm), style = SkwirlTheme.typography.bodyLarge)
        }
        JourneyRouteSchematic(schematic, planning.selectedCheckpointId, Modifier.journeyMapDraw(onMapDraw))
        RouteStats(route, stops, format)
        ForecastNotes(forecast)
        val road = remember(planning.structures, plan, evaluation) { planning.road }
        RoadStatusSection(road, planning.roadside)
        Text(
            stringResource(
                when (plan.providedRoute.source) {
                    RouteSource.DEMO_FIXTURE -> R.string.journey_route_demo_source
                    RouteSource.MAPBOX_DIRECTIONS -> R.string.journey_route_mapbox_source
                    RouteSource.OSRM -> R.string.journey_route_osrm_source
                },
            ),
            style = SkwirlTheme.typography.bodySmall,
            color = SkwirlTheme.colorScheme.onSurfaceVariant,
        )
        JourneyStartButton(planning, setStarted)
    }
}

/**
 * Distance and driving time as Weather-style tiles: "182.6 km", "2h 30m"; TalkBack hears the full words. Side by side,
 * or one above the other at large font, as Weather's details, so a label or a number never breaks mid-word.
 */
@Composable
private fun RouteStats(
    route: Route,
    stops: Duration,
    format: JourneyRouteFormat,
) {
    // Rounded like the hero's "on the road" so both read the same minutes.
    val drive = Duration.ofSeconds(route.totalDriveSeconds.roundToLong()).roundedToMinutes()
    val distanceLabel = stringResource(R.string.journey_stat_distance)
    val driveLabel = stringResource(if (route.degradedEta) R.string.journey_stat_drive_estimate else R.string.journey_stat_drive)
    val stopsText = if (stops.isZero) null else stringResource(R.string.journey_stat_stops, format.duration(stops))
    val distance = @Composable { tileModifier: Modifier ->
        StatTile(
            label = distanceLabel,
            value = format.kilometers(route.totalMeters),
            unit = stringResource(R.string.journey_unit_km),
            contentDescription = "$distanceLabel, ${format.distance(route.totalMeters)}",
            modifier = tileModifier,
        )
    }
    val driving = @Composable { tileModifier: Modifier ->
        StatTile(
            label = driveLabel,
            value = format.durationShort(drive),
            contentDescription = listOfNotNull(driveLabel, format.duration(drive), stopsText).joinToString(", "),
            modifier = tileModifier,
            supportingText = stopsText,
            iconRes = SkwirlIcons.Clock,
        )
    }
    val gap = Arrangement.spacedBy(SkwirlTheme.spacing.space3)
    if (isLargeFont()) {
        Column(verticalArrangement = gap) {
            distance(Modifier.fillMaxWidth())
            driving(Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = gap) {
            distance(Modifier.weight(1f).fillMaxHeight())
            driving(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** Only what needs attention: gaps in coverage, stale data and a failed refresh. The rest is under "About this forecast". */
@Composable
private fun ForecastNotes(forecast: RouteForecastStatus) {
    val warning = SkwirlTheme.colors.hazardCaution.accent
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        when {
            forecast.sampledCount == 0 -> {
                JourneyIconLine(SkwirlIcons.Offline, stringResource(R.string.journey_route_no_coverage), tint = warning)
            }

            forecast.completeCount < forecast.totalCount -> {
                JourneyIconLine(
                    SkwirlIcons.Offline,
                    stringResource(R.string.journey_route_partial_coverage, forecast.completeCount, forecast.totalCount),
                    tint = warning,
                )
            }

            else -> {
                Unit
            }
        }
        if (forecast.hasStaleData) {
            JourneyIconLine(
                SkwirlIcons.Clock,
                stringResource(R.string.journey_route_stale_forecasts),
                tint = warning,
            )
        }
        if (forecast.hasRefreshError) {
            JourneyIconLine(
                SkwirlIcons.Error,
                stringResource(R.string.journey_route_refresh_failed),
                tint = SkwirlTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun JourneyStartButton(
    planning: PlanningState.Ready,
    setStarted: (Boolean) -> Unit,
) {
    val started = planning.started
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        if (started) {
            Text(
                text = stringResource(R.string.journey_started),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Button(
            onClick = { setStarted(!started) },
            modifier = Modifier.fillMaxWidth().journeyButton(),
            enabled = started || planning.canStart,
            colors = ButtonDefaults.buttonColors(disabledContentColor = SkwirlTheme.colorScheme.onSurfaceVariant),
        ) {
            Text(stringResource(if (started) R.string.journey_end else R.string.journey_start))
        }
    }
}

/** Coverage and forecast age for whoever wants the evidence; collapsed by default. */
@Composable
internal fun ForecastAbout(
    evaluation: JourneyEvaluation,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val forecast = remember(evaluation) { evaluation.forecastStatus() }
    val format = rememberRouteFormat()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        JourneyExpander(
            expanded = expanded,
            toggle = { expanded = !expanded },
            collapsedLabel = stringResource(R.string.journey_forecast_about),
            expandedLabel = stringResource(R.string.journey_forecast_about),
        )
        if (expanded) {
            ForecastEvidence(forecast, evaluation.evaluatedAt, format)
        }
    }
}

@Composable
private fun ForecastEvidence(
    forecast: RouteForecastStatus,
    evaluatedAt: Instant,
    format: JourneyRouteFormat,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        Text(
            when {
                forecast.sampledCount == 0 -> {
                    stringResource(R.string.journey_route_no_coverage)
                }

                forecast.completeCount == forecast.totalCount -> {
                    stringResource(R.string.journey_route_full_coverage, forecast.totalCount)
                }

                else -> {
                    stringResource(R.string.journey_route_partial_coverage, forecast.completeCount, forecast.totalCount)
                }
            },
            style = SkwirlTheme.typography.bodyMedium,
        )
        val oldest = forecast.oldestRetrievedAt
        Text(
            if (oldest == null) {
                stringResource(R.string.journey_forecast_age_unavailable)
            } else {
                stringResource(R.string.journey_route_oldest_forecast, format.age(oldest, evaluatedAt))
            },
            style = SkwirlTheme.typography.bodyMedium,
        )
        Text(stringResource(R.string.journey_smart_fixed_duration), style = SkwirlTheme.typography.bodyMedium)
    }
}

internal fun JourneyEvaluation.worstSeverity(): Severity =
    checkpoints.map { it.assessed.assessment.severity }.maxByOrNull { it.rank() } ?: Severity.UNKNOWN

/** Percent of the route distance whose hazard zone is LOW, or null when there are no zones. */
internal fun JourneyEvaluation.calmShare(totalMeters: Double): Int? {
    if (zones.isEmpty() || totalMeters <= 0.0) return null
    val calm = zones.filter { it.severity == Severity.LOW }.sumOf { it.endDistanceMeters - it.startDistanceMeters }
    return (calm / totalMeters * PERCENT).roundToInt().coerceIn(0, PERCENT)
}

@Composable
internal fun Severity.accent(): Color =
    when (this) {
        Severity.LOW -> SkwirlTheme.colors.hazardLow.accent
        Severity.CAUTION -> SkwirlTheme.colors.hazardCaution.accent
        Severity.HIGH -> SkwirlTheme.colors.hazardHigh.accent
        Severity.UNKNOWN -> SkwirlTheme.colors.hazardUnknown.accent
    }
