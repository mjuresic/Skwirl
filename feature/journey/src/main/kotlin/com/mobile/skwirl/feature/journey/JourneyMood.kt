package com.mobile.skwirl.feature.journey

import com.mobile.skwirl.core.designsystem.component.MascotPose
import com.mobile.skwirl.core.designsystem.icon.WeatherIconType
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.domain.hazard.HazardKind
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.JourneyEvaluation
import com.mobile.skwirl.core.domain.weather.WeatherCategory
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

/** What the hero says about a trip: the sky, the mascot's pose and the line it speaks. */
internal data class JourneyMood(
    val sky: WeatherIconType,
    val daypart: Daypart,
    val pose: MascotPose,
    val remark: JourneyRemark,
)

internal sealed interface JourneyRemark {
    data object Clear : JourneyRemark

    data object Unknown : JourneyRemark

    data class Hazard(
        val kind: HazardKind,
        val severity: Severity,
        val at: ZonedDateTime,
    ) : JourneyRemark
}

/**
 * The sky and pose follow the worst stretch of the trip (the checkpoint with the most severe reason); with no reason,
 * the destination at arrival. Ties keep the earliest checkpoint, the first one the driver meets.
 */
internal fun JourneyEvaluation.mood(): JourneyMood {
    val worst =
        checkpoints
            .flatMap { step ->
                step.assessed.assessment.reasons
                    .map { step to it }
            }.maxByOrNull { (_, reason) -> reason.severity.rank() }
    val focus = worst?.first ?: checkpoints.last()
    val checkpoint = focus.assessed.checkpoint
    val point = checkpoint.position.point
    val daypart = if (isDaylight(point.latitude, point.longitude, checkpoint.arrival)) Daypart.DAY else Daypart.NIGHT
    val category =
        focus.weather
            ?.weather
            ?.condition
            ?.category
    val remark =
        when {
            worst != null -> {
                JourneyRemark.Hazard(worst.second.kind, worst.second.severity, checkpoint.localArrival)
            }

            checkpoints.any { it.assessed.assessment.severity == Severity.UNKNOWN } -> {
                JourneyRemark.Unknown
            }

            else -> {
                JourneyRemark.Clear
            }
        }
    val pose =
        when (remark) {
            is JourneyRemark.Hazard -> remark.kind.pose()
            JourneyRemark.Unknown -> MascotPose.CLOUDY
            JourneyRemark.Clear -> if (daypart == Daypart.DAY && category in SUNLIT) MascotPose.SUNNY else MascotPose.WELCOME
        }
    return JourneyMood(category.iconType(), daypart, pose, remark)
}

private val SUNLIT = setOf(WeatherCategory.CLEAR, WeatherCategory.PARTLY_CLOUDY)

private fun HazardKind.pose(): MascotPose =
    when (this) {
        HazardKind.RAIN -> MascotPose.RAIN
        HazardKind.SNOWFALL -> MascotPose.SNOW
        HazardKind.POTENTIAL_FREEZING -> MascotPose.ICE
        HazardKind.WIND_GUST -> MascotPose.WINDY
        HazardKind.LOW_AIR_TEMPERATURE -> MascotPose.COLD
        HazardKind.LOW_VISIBILITY -> MascotPose.CLOUDY
    }

/** Driver-facing order: a known hazard outranks a gap in the data, which outranks a calm hour. */
internal fun Severity.rank(): Int = DriverOrder.indexOf(this)

private val DriverOrder = listOf(Severity.LOW, Severity.UNKNOWN, Severity.CAUTION, Severity.HIGH)

internal fun WeatherCategory?.iconType(): WeatherIconType =
    when (this) {
        WeatherCategory.CLEAR -> WeatherIconType.CLEAR
        WeatherCategory.PARTLY_CLOUDY -> WeatherIconType.PARTLY_CLOUDY
        WeatherCategory.OVERCAST -> WeatherIconType.CLOUDY
        WeatherCategory.FOG -> WeatherIconType.FOG
        WeatherCategory.DRIZZLE -> WeatherIconType.DRIZZLE
        WeatherCategory.FREEZING_DRIZZLE, WeatherCategory.FREEZING_RAIN -> WeatherIconType.FREEZING_RAIN
        WeatherCategory.RAIN -> WeatherIconType.RAIN
        WeatherCategory.RAIN_SHOWERS -> WeatherIconType.SHOWERS
        WeatherCategory.SNOW, WeatherCategory.SNOW_SHOWERS -> WeatherIconType.SNOW
        WeatherCategory.THUNDERSTORM -> WeatherIconType.THUNDERSTORM
        WeatherCategory.UNKNOWN, null -> WeatherIconType.UNKNOWN
    }

/**
 * Whether the sun is above the horizon (NOAA low-precision solar position, about a minute of error), counting
 * refraction and the solar disc (−0.833°). Only picks the sky's hue, so the approximation is enough.
 */
@Suppress("MagicNumber") // Published NOAA series coefficients.
internal fun isDaylight(
    latitude: Double,
    longitude: Double,
    at: Instant,
): Boolean {
    val utc = at.atZone(ZoneOffset.UTC)
    val hours = utc.hour + utc.minute / 60.0 + utc.second / 3600.0
    val gamma = 2 * Math.PI / 365 * (utc.dayOfYear - 1 + (hours - 12) / 24)
    val declination =
        0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) - 0.006758 * cos(2 * gamma) +
            0.000907 * sin(2 * gamma) - 0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)
    val equationOfTime =
        229.18 * (0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) - 0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma))
    val solarMinutes = hours * 60 + equationOfTime + 4 * longitude
    val hourAngle = Math.toRadians(solarMinutes / 4 - 180)
    val lat = Math.toRadians(latitude)
    val cosZenith = (sin(lat) * sin(declination) + cos(lat) * cos(declination) * cos(hourAngle)).coerceIn(-1.0, 1.0)
    return 90 - Math.toDegrees(acos(cosZenith)) > -0.833
}
