package com.mobile.skwirl.feature.journey.checkpoints

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.icon.WeatherIcon
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.hazard.HazardKind
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.JourneyCheckpointEvaluation
import com.mobile.skwirl.core.domain.journey.RouteWeatherSample
import com.mobile.skwirl.core.domain.weather.WeatherCategory
import com.mobile.skwirl.feature.journey.JourneyHazardLine
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.iconType
import com.mobile.skwirl.feature.journey.route.JourneyRouteFormat
import java.time.Instant

/** Weather's way of saying it: the sky, a big "11°" and the condition, nothing else. */
@Composable
private fun ForecastHeadline(
    sample: RouteWeatherSample,
    format: JourneyRouteFormat,
) {
    val weather = sample.weather
    val temperature = weather.temperature?.value
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3)) {
        WeatherIcon(weather.condition?.category.iconType(), Modifier.size(WeatherGlyph))
        if (temperature != null) {
            // "11°" on screen; the spoken text says "11 degrees Celsius".
            val spoken = format.temperature(temperature)
            Text(
                format.temperatureShort(temperature),
                modifier = Modifier.semantics { contentDescription = spoken },
                style = SkwirlTheme.typography.headlineMedium,
            )
        }
        Column {
            Text(stringResource(weather.condition?.category.labelRes()), style = SkwirlTheme.typography.titleMedium)
            if (temperature == null) {
                Text(
                    stringResource(R.string.journey_checkpoint_temperature_unavailable),
                    style = SkwirlTheme.typography.bodySmall,
                    color = SkwirlTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun CheckpointForecastDetails(
    step: JourneyCheckpointEvaluation,
    sample: RouteWeatherSample,
    evaluatedAt: Instant,
    format: JourneyRouteFormat,
) {
    val weather = sample.weather
    val assessment = step.assessed.assessment
    val zone = step.assessed.checkpoint.displayZone
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        ForecastHeadline(sample, format)
        // Which forecast hour the rating comes from; only worth saying when there is a risk to explain (V-014).
        if (sample.hazardHours.isNotEmpty() && assessment.severity in RiskSeverities) {
            Text(
                stringResource(R.string.journey_hazard_summary_hour, format.clock(assessment.hour.atZone(zone))),
                style = SkwirlTheme.typography.bodyMedium,
            )
        }
        val reasonHours = remember(step) { step.reasonHours() }
        assessment.reasons.forEach { reason ->
            val label = stringResource(reason.kind.labelRes())
            val at = reasonHours[reason]
            val severity = stringResource(reason.severity.level().labelRes)
            JourneyHazardLine(
                level = reason.severity.level(),
                text =
                    if (at == null) {
                        stringResource(R.string.journey_reason, label, severity)
                    } else {
                        stringResource(R.string.journey_reason_at, label, severity, format.clock(at.atZone(zone)))
                    },
            )
        }
        val retrievedAt = step.retrievedAt
        Text(
            if (retrievedAt == null) {
                stringResource(R.string.journey_forecast_age_unavailable)
            } else {
                val message = if (step.isStaleAt(evaluatedAt)) R.string.journey_checkpoint_stale else R.string.journey_checkpoint_age
                stringResource(message, format.age(retrievedAt, evaluatedAt))
            },
            style = SkwirlTheme.typography.bodySmall,
            color = SkwirlTheme.colorScheme.onSurfaceVariant,
        )
        if (step.refreshError != null) Text(stringResource(R.string.journey_route_refresh_failed), style = SkwirlTheme.typography.bodySmall)
    }
}

private val WeatherGlyph = 40.dp

@StringRes
internal fun HazardKind.labelRes(): Int =
    when (this) {
        HazardKind.WIND_GUST -> R.string.journey_reason_gust
        HazardKind.LOW_VISIBILITY -> R.string.journey_reason_visibility
        HazardKind.LOW_AIR_TEMPERATURE -> R.string.journey_reason_cold
        HazardKind.POTENTIAL_FREEZING -> R.string.journey_reason_freezing
        HazardKind.RAIN -> R.string.journey_reason_rain
        HazardKind.SNOWFALL -> R.string.journey_reason_snow
    }

@StringRes
internal fun WeatherCategory?.labelRes(): Int =
    when (this) {
        WeatherCategory.CLEAR -> R.string.journey_weather_clear
        WeatherCategory.PARTLY_CLOUDY -> R.string.journey_weather_partly_cloudy
        WeatherCategory.OVERCAST -> R.string.journey_weather_overcast
        WeatherCategory.FOG -> R.string.journey_weather_fog
        WeatherCategory.DRIZZLE -> R.string.journey_weather_drizzle
        WeatherCategory.FREEZING_DRIZZLE -> R.string.journey_weather_freezing_drizzle
        WeatherCategory.RAIN -> R.string.journey_weather_rain
        WeatherCategory.FREEZING_RAIN -> R.string.journey_weather_freezing_rain
        WeatherCategory.SNOW -> R.string.journey_weather_snow
        WeatherCategory.RAIN_SHOWERS -> R.string.journey_weather_rain_showers
        WeatherCategory.SNOW_SHOWERS -> R.string.journey_weather_snow_showers
        WeatherCategory.THUNDERSTORM -> R.string.journey_weather_thunderstorm
        WeatherCategory.UNKNOWN, null -> R.string.journey_weather_unknown
    }

private val RiskSeverities = setOf(Severity.CAUTION, Severity.HIGH)
