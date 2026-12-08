package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.time.toLocalDateIn
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Metres
import com.mobile.skwirl.core.domain.weather.Percent
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private const val PERCENT_PER_UNIT = 100.0
private const val METRES_PER_KILOMETRE = 1000

/**
 * Formats values for one place and one [today]. Numbers, times and day names follow [locale]; units are the SI symbols.
 * Not thread-safe ([NumberFormat]); create one per mapping.
 */
internal class WeatherFormatter(
    private val locale: Locale,
    private val zone: ZoneId,
    private val today: LocalDate,
) {
    private val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).localisedFor(locale)
    private val shortDateFormat = DateTimeFormatter.ofPattern("d MMM", locale).localisedFor(locale)
    private val dayDateFormat = DateTimeFormatter.ofPattern("EEE d MMM", locale).localisedFor(locale)
    private val integers = NumberFormat.getIntegerInstance(locale)
    private val percents = NumberFormat.getPercentInstance(locale)
    private val oneDecimal =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 1
            roundingMode = RoundingMode.HALF_UP
        }

    fun temperature(value: Celsius?): TemperatureUi? =
        value?.let {
            val degrees = it.value.roundToInt()
            val number = integers.format(degrees)
            TemperatureUi(celsius = it.value, degrees = degrees, text = "$number°C", shortText = "$number°")
        }

    fun percent(value: Percent?): PercentUi? = value?.let { PercentUi(it.value, percents.format(it.value / PERCENT_PER_UNIT)) }

    fun speed(value: KmPerHour?): SpeedUi? =
        value?.let {
            val rounded = it.value.roundToInt()
            SpeedUi(kilometresPerHour = it.value, rounded = rounded, text = "${integers.format(rounded)} km/h")
        }

    fun visibility(value: Metres?): VisibilityUi? =
        value?.let {
            if (it.value < METRES_PER_KILOMETRE) {
                val wholeMetres = it.value.roundToInt()
                val text = "${integers.format(wholeMetres)} m"
                VisibilityUi(it.value, wholeMetres.toDouble(), DistanceUnit.METRES, text)
            } else {
                val kilometres = (it.value / METRES_PER_KILOMETRE).toBigDecimal().setScale(1, RoundingMode.HALF_UP).toDouble()
                VisibilityUi(it.value, kilometres, DistanceUnit.KILOMETRES, "${oneDecimal.format(kilometres)} km")
            }
        }

    fun time(instant: Instant): String = timeFormat.format(instant.atZone(zone))

    /** [time], with the UTC offset when the clock shows this local time twice (autumn DST change). */
    fun hourTime(instant: Instant): String {
        val local = instant.atZone(zone)
        if (zone.rules.getValidOffsets(local.toLocalDateTime()).size < 2) return time(instant)
        val offset = if (local.offset == ZoneOffset.UTC) "+00:00" else local.offset.id
        return "${time(instant)} UTC$offset"
    }

    fun timestamp(instant: Instant): TimestampUi {
        val date = instant.toLocalDateIn(zone)
        return TimestampUi(
            instant = instant,
            time = time(instant),
            date = if (date == today) null else shortDateFormat.format(date),
        )
    }

    fun dayDate(date: LocalDate): String = dayDateFormat.format(date)

    fun weekdayShort(date: LocalDate): String = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)

    fun weekdayName(date: LocalDate): String = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
}

private fun DateTimeFormatter.localisedFor(locale: Locale): DateTimeFormatter = withLocale(locale).withDecimalStyle(DecimalStyle.of(locale))
