package com.mobile.skwirl.feature.journey

import android.icu.text.MeasureFormat
import android.icu.text.NumberFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    private val measures =
        MeasureFormat.getInstance(
            locale,
            MeasureFormat.FormatWidth.WIDE,
            NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 },
        )
    private val dateTime =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (use24HourTime) "yMMMdHm" else "yMMMdhm") + " O", locale)

    fun localTime(time: ZonedDateTime): String = dateTime.format(time)

    fun distance(meters: Double): String = measures.format(Measure(meters / METERS_PER_KILOMETER, MeasureUnit.KILOMETER))

    fun temperature(celsius: Double): String = measures.format(Measure(celsius, MeasureUnit.CELSIUS))

    fun age(
        retrievedAt: Instant,
        evaluatedAt: Instant,
    ): String = duration(Duration.between(retrievedAt, evaluatedAt).coerceAtLeast(Duration.ZERO))

    fun duration(duration: Duration): String {
        val minutes = Measure(duration.toMinutesPart(), MeasureUnit.MINUTE)
        val hours = duration.toHours()
        return if (hours > 0) measures.formatMeasures(Measure(hours, MeasureUnit.HOUR), minutes) else measures.format(minutes)
    }

    private companion object {
        const val METERS_PER_KILOMETER = 1000
    }
}
