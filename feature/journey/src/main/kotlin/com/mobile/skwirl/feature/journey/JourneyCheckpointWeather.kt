package com.mobile.skwirl.feature.journey

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.hazard.HazardKind
import com.mobile.skwirl.core.domain.journey.JourneyCheckpointEvaluation
import com.mobile.skwirl.core.domain.journey.RouteWeatherSample
import com.mobile.skwirl.core.domain.weather.WeatherCategory
import java.time.Instant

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
    val condition = stringResource(weather.condition?.category.labelRes())
    val temperature =
        weather.temperature?.let { format.temperature(it.value) }
            ?: stringResource(R.string.journey_checkpoint_temperature_unavailable)
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        Text(stringResource(R.string.journey_checkpoint_weather, condition, temperature))
        if (sample.hazardHours.isNotEmpty()) {
            Text(stringResource(R.string.journey_hazard_summary_hour, format.localTime(assessment.hour.atZone(zone))))
        }
        val reasonHours = remember(step) { step.reasonHours() }
        assessment.reasons.forEach { reason ->
            val label = stringResource(reason.kind.labelRes())
            val at = reasonHours[reason]
            val severity = stringResource(reason.severity.level().labelRes)
            Text(
                if (at == null) {
                    stringResource(R.string.journey_reason, label, severity)
                } else {
                    stringResource(R.string.journey_reason_at, label, severity, format.localTime(at.atZone(zone)))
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
        )
        if (step.refreshError != null) Text(stringResource(R.string.journey_route_refresh_failed))
    }
}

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
private fun WeatherCategory?.labelRes(): Int =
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
