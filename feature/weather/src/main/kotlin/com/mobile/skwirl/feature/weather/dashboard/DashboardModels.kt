package com.mobile.skwirl.feature.weather.dashboard

import androidx.compose.runtime.Immutable
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import java.time.Instant
import java.time.LocalDate

// Presentation models of the dashboard sections. All times are in the place's time zone. Every value is nullable where
// the forecast may not have it: `null` renders as "—" and is spoken as "not available", never as zero.
// Texts are formatted for the current locale; the raw numbers beside them are for spoken descriptions.

@Immutable
data class PlaceUi(
    val name: String,
    val region: String?,
    val country: String?,
)

/** [degrees] is the rounded value shown by [text] ("18°C") and [shortText] ("18°"). */
@Immutable
data class TemperatureUi(
    val celsius: Double,
    val degrees: Int,
    val text: String,
    val shortText: String,
)

@Immutable
data class PercentUi(
    val value: Int,
    val text: String,
)

@Immutable
data class SpeedUi(
    val kilometresPerHour: Double,
    val rounded: Int,
    val text: String,
)

enum class DistanceUnit {
    METRES,
    KILOMETRES,
}

/** [amount] is in [unit], rounded as shown: metres if [metres] is below 1000, else kilometres, at most one decimal. */
@Immutable
data class VisibilityUi(
    val metres: Double,
    val amount: Double,
    val unit: DistanceUnit,
    val text: String,
)

/** [date] is `null` when [instant] falls on today at the place. */
@Immutable
data class TimestampUi(
    val instant: Instant,
    val time: String,
    val date: String?,
)

enum class AgeUnit {
    JUST_NOW,
    MINUTES,
    HOURS,
    DAYS,
}

/** Whole [unit]s since retrieval; [amount] is zero for [AgeUnit.JUST_NOW]. */
@Immutable
data class AgeUi(
    val unit: AgeUnit,
    val amount: Int,
)

/**
 * @property localTime the time now at the place, with [localDate] / [localDateText] beside it.
 * @property conditions `null` means no forecast covers the current time ("No forecast for the current time").
 * @property high today's forecast maximum.
 * @property low today's forecast minimum.
 * @property retrievedAt when the forecast was fetched, as opposed to the time it is valid for.
 */
@Immutable
data class HeroUi(
    val localTime: TimestampUi,
    val localDate: LocalDate,
    val localDateText: String,
    val conditions: HeroConditionsUi?,
    val high: TemperatureUi?,
    val low: TemperatureUi?,
    val retrievedAt: TimestampUi,
)

/** Model forecast values for the current hour, valid at [validAt]. Not an observation. */
@Immutable
data class HeroConditionsUi(
    val validAt: TimestampUi,
    val temperature: TemperatureUi?,
    val condition: WeatherCondition?,
    val feelsLike: TemperatureUi?,
)

/**
 * @property hours up to 24 entries from the current hour; an hour the forecast lacks stays as an entry with no values.
 * @property precipitationSummary `null` when any of the 24 hours has no probability.
 * @property forecastEndsAt set when the forecast stops before the 24 hours do.
 */
@Immutable
data class HourlyUi(
    val hours: List<HourUi>,
    val precipitationSummary: PrecipitationSummaryUi?,
    val forecastEndsAt: TimestampUi?,
)

/**
 * [isNow] labels the current hour "Now"; [startsTomorrow] marks the first entry after midnight; [isTomorrow] is true
 * for every entry on the next local calendar day. [time] is the label to show and to speak: it carries the UTC offset
 * when the local time occurs twice, so the two entries differ.
 */
@Immutable
data class HourUi(
    val instant: Instant,
    val time: String,
    val isNow: Boolean,
    val startsTomorrow: Boolean,
    val isTomorrow: Boolean = startsTomorrow,
    val temperature: TemperatureUi?,
    val condition: WeatherCondition?,
    val precipitationProbability: PercentUi?,
)

@Immutable
sealed interface PrecipitationSummaryUi {
    /** Every hour has a probability of zero. */
    data object NoneExpected : PrecipitationSummaryUi

    /** The highest probability, at the earliest [hour] that has it. */
    @Immutable
    data class Peak(
        val probability: PercentUi,
        val hour: HourUi,
    ) : PrecipitationSummaryUi
}

/** [scale] is shared by every range bar; `null` when there is no temperature at all. */
@Immutable
data class DailyUi(
    val days: List<DayUi>,
    val scale: TemperatureScaleUi?,
)

@Immutable
data class TemperatureScaleUi(
    val minCelsius: Double,
    val maxCelsius: Double,
)

/**
 * One local calendar date.
 *
 * @property rangeBar `null` when the low or the high is missing.
 * @property currentMarker position of the current forecast temperature on the scale; only today can have one.
 */
@Immutable
data class DayUi(
    val date: LocalDate,
    val isToday: Boolean,
    val weekdayShort: String,
    val weekdayName: String,
    val condition: WeatherCondition?,
    val precipitationProbability: PercentUi?,
    val low: TemperatureUi?,
    val high: TemperatureUi?,
    val rangeBar: RangeBarUi?,
    val currentMarker: Float?,
)

/** Fractions of the shared scale, `0..1`. When [start] equals [end], draw the minimum-width bar centred there. */
@Immutable
data class RangeBarUi(
    val start: Float,
    val end: Float,
)

/** [visibility] comes from the hourly series, so [visibilityAt] names the hour it is for. */
@Immutable
data class DetailsUi(
    val humidity: PercentUi?,
    val wind: SpeedUi?,
    val gusts: SpeedUi?,
    val visibility: VisibilityUi?,
    val visibilityAt: TimestampUi?,
    val sunrise: TimestampUi?,
    val sunset: TimestampUi?,
)

@Immutable
data class AttributionUi(
    val sourceName: String,
    val url: String,
)
