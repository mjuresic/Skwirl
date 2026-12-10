package com.mobile.skwirl.feature.journey

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.RouteSource
import java.time.Duration
import java.time.Instant
import kotlin.math.ceil

private const val SECONDS_PER_MINUTE = 60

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
    val format = rememberRouteFormat()
    val stops = plan.inputs.stops.fold(Duration.ZERO) { total, stop -> total.plus(stop.dwell) }
    val drive = Duration.ofMinutes(ceil(route.totalDriveSeconds / SECONDS_PER_MINUTE).toLong())
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(SkwirlTheme.spacing.space4),
            verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
        ) {
            Text(
                text = stringResource(R.string.journey_route_summary),
                modifier =
                    Modifier.semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
                style = SkwirlTheme.typography.titleLarge,
            )
            Text(stringResource(R.string.journey_route_distance, format.distance(route.totalMeters)))
            Text(
                stringResource(
                    if (route.degradedEta) R.string.journey_route_drive_time_estimate else R.string.journey_route_drive_time,
                    format.duration(drive),
                ),
            )
            Text(stringResource(R.string.journey_route_stop_time, format.duration(stops)))
            Text(stringResource(R.string.journey_route_total_time, format.duration(drive.plus(stops))))
            Text(
                stringResource(
                    when (plan.providedRoute.source) {
                        RouteSource.DEMO_FIXTURE -> R.string.journey_route_demo_source
                        RouteSource.MAPBOX_DIRECTIONS -> R.string.journey_route_mapbox_source
                        RouteSource.OSRM -> R.string.journey_route_osrm_source
                    },
                ),
                style = SkwirlTheme.typography.bodyMedium,
            )
            RouteForecastSummary(forecast, evaluation.evaluatedAt, format)
            JourneyRouteSchematic(schematic, planning.selectedCheckpointId, Modifier.journeyMapDraw(onMapDraw))
            JourneyStartButton(planning, setStarted)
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
            modifier = Modifier.journeyButton(),
            enabled = started || planning.canStart,
            colors = ButtonDefaults.buttonColors(disabledContentColor = SkwirlTheme.colorScheme.onSurfaceVariant),
        ) {
            Text(stringResource(if (started) R.string.journey_end else R.string.journey_start))
        }
    }
}

@Composable
private fun RouteForecastSummary(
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
        )
        val oldest = forecast.oldestRetrievedAt
        Text(
            if (oldest == null) {
                stringResource(R.string.journey_forecast_age_unavailable)
            } else {
                stringResource(R.string.journey_route_oldest_forecast, format.age(oldest, evaluatedAt))
            },
        )
        if (forecast.hasStaleData) Text(stringResource(R.string.journey_route_stale_forecasts))
        if (forecast.hasRefreshError) Text(stringResource(R.string.journey_route_refresh_failed))
    }
}
