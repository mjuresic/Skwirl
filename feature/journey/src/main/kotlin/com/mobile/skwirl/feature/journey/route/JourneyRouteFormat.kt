package com.mobile.skwirl.feature.journey.route

import android.icu.text.MeasureFormat
import android.icu.text.NumberFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.mobile.skwirl.feature.journey.journeyLocale
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun rememberRouteFormat(): JourneyRouteFormat {
    val locale = journeyLocale()
    val use24HourTime = DateFormat.is24HourFormat(LocalContext.current)
    return remember(locale, use24HourTime) { JourneyRouteFormat(locale, use24HourTime) }
}

internal class JourneyRouteFormat(
    locale: Locale,
    use24HourTime: Boolean,
) {
    private val number = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }
    private val wholeNumber = NumberFormat.getIntegerInstance(locale)
    private val measures = MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.WIDE, number)
    private val narrowMeasures = MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.NARROW, number)
    private val shortMeasures = MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT, number)
    private val clock = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (use24HourTime) "Hm" else "hm"), locale)
    private val day = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEMMMd"), locale)

    /** Wall-clock time only, for glanceable places (hero, strip). Screen-reader text keeps [localTime]. */
    fun clock(time: ZonedDateTime): String = clock.format(time)

    fun day(time: ZonedDateTime): String = day.format(time)

    fun distance(meters: Double): String = measures.format(Measure(meters / METERS_PER_KILOMETER, MeasureUnit.KILOMETER))

    /** Kilometres as a bare number, for a tile that shows the unit symbol on its own. */
    fun kilometers(meters: Double): String = number.format(meters / METERS_PER_KILOMETER)

    fun temperature(celsius: Double): String = measures.format(Measure(celsius, MeasureUnit.CELSIUS))

    /** "11°": the glanceable form, rounded like Weather's numerals. Pair it with [temperature] for screen readers. */
    fun temperatureShort(celsius: Double): String = "${wholeNumber.format(celsius.roundToInt())}°"

    /** "13.2 km": the glanceable form. Pair it with [distance] for screen readers. */
    fun distanceShort(meters: Double): String = shortMeasures.format(Measure(meters / METERS_PER_KILOMETER, MeasureUnit.KILOMETER))

    fun age(
        retrievedAt: Instant,
        evaluatedAt: Instant,
    ): String = duration(Duration.between(retrievedAt, evaluatedAt).coerceAtLeast(Duration.ZERO))

    fun duration(duration: Duration): String {
        val minutes = Measure(duration.toMinutesPart(), MeasureUnit.MINUTE)
        val hours = duration.toHours()
        return if (hours > 0) measures.formatMeasures(Measure(hours, MeasureUnit.HOUR), minutes) else measures.format(minutes)
    }

    /** "2h 30m": the glanceable form for tiles. Pair it with [duration] for screen readers. */
    fun durationShort(duration: Duration): String {
        val minutes = Measure(duration.toMinutesPart(), MeasureUnit.MINUTE)
        val hours = duration.toHours()
        return if (hours > 0) narrowMeasures.formatMeasures(Measure(hours, MeasureUnit.HOUR), minutes) else narrowMeasures.format(minutes)
    }

    private companion object {
        const val METERS_PER_KILOMETER = 1000
    }
}
