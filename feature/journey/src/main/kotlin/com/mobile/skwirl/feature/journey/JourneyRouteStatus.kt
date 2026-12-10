package com.mobile.skwirl.feature.journey

import android.icu.text.MeasureFormat
import android.icu.text.NumberFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.JourneyPlan
import com.mobile.skwirl.core.domain.journey.RouteSource
import java.time.Duration
import kotlin.math.ceil

@Composable
internal fun RouteStatus(
    planning: PlanningState,
    modifier: Modifier = Modifier,
    showIdle: Boolean = false,
) {
    if (planning == PlanningState.Idle && !showIdle) return
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .padding(SkwirlTheme.spacing.space4)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
        ) {
            when (planning) {
                PlanningState.Idle -> {
                    Text(stringResource(R.string.journey_preview_empty))
                }

                PlanningState.Loading -> {
                    Text(stringResource(R.string.journey_planning))
                }

                is PlanningState.Failed -> {
                    Text(
                        text = stringResource(planning.error.messageRes()),
                        color = SkwirlTheme.colorScheme.error,
                    )
                }

                is PlanningState.Ready -> {
                    RoutePreview(planning.plan.preview())
                }
            }
        }
    }
}

internal data class PreviewRoute(
    val kilometers: Double,
    val driveTime: Duration,
    val source: RouteSource,
    val approximate: Boolean,
)

private const val METERS_PER_KILOMETER = 1000
private const val SECONDS_PER_MINUTE = 60

private fun JourneyPlan.preview(): PreviewRoute {
    val route = providedRoute.route
    return PreviewRoute(
        kilometers = route.totalMeters / METERS_PER_KILOMETER,
        driveTime = Duration.ofMinutes(ceil(route.totalDriveSeconds / SECONDS_PER_MINUTE).toLong()),
        source = providedRoute.source,
        approximate = route.degradedEta,
    )
}

@Composable
internal fun RoutePreview(preview: PreviewRoute) {
    val locale = journeyLocale()
    val numberFormat = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }
    val format = MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.WIDE, numberFormat)
    val distance = format.format(Measure(preview.kilometers, MeasureUnit.KILOMETER))
    val hours = preview.driveTime.toHours()
    val minutes = Measure(preview.driveTime.toMinutesPart(), MeasureUnit.MINUTE)
    val duration =
        if (hours > 0) format.formatMeasures(Measure(hours, MeasureUnit.HOUR), minutes) else format.format(minutes)
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        Text(
            text = stringResource(R.string.journey_route_preview),
            style = SkwirlTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.journey_route_distance, distance))
        Text(
            stringResource(
                if (preview.approximate) R.string.journey_route_drive_time_estimate else R.string.journey_route_drive_time,
                duration,
            ),
        )
        Text(
            text =
                stringResource(
                    when (preview.source) {
                        RouteSource.DEMO_FIXTURE -> R.string.journey_route_demo_source
                        RouteSource.MAPBOX_DIRECTIONS -> R.string.journey_route_mapbox_source
                    },
                ),
            style = SkwirlTheme.typography.bodyMedium,
        )
    }
}
