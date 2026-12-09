package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.Metres
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone

private const val TOLERANCE = 0.001f

class DashboardPresentationTest {
    private fun content(
        forecast: Forecast,
        now: Instant = forecast.retrievedAt,
        locale: Locale = Locale.UK,
    ) = DashboardStateReducer().reduce(snapshot(forecast), attempt = null, now = now, locale = locale) as WeatherUiState.Content

    private fun <T> withDeviceZone(
        id: String,
        block: () -> T,
    ): T {
        val original = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(id))
        return try {
            block()
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun `next 24 hours start at the current hour of the place, not of the device`() =
        withDeviceZone("America/Los_Angeles") {
            val retrieved = Instant.parse("2026-06-15T12:00:00Z") // 17:45 in Kathmandu

            val content = content(forecast(place = Kathmandu, retrievedAt = retrieved))

            val hours = content.hourly.hours
            assertEquals(24, hours.size)
            assertEquals(Instant.parse("2026-06-15T11:15:00Z"), hours.first().instant)
            assertEquals("17:00", hours.first().time)
            assertTrue(hours.first().isNow)
            assertEquals(1, hours.count { it.isNow })
            assertEquals("00:00", hours.single { it.startsTomorrow }.time)
            assertEquals("17:45", content.hero.localTime.time)
            assertEquals(LocalDate.of(2026, 6, 15), content.hero.localDate)
            assertEquals("Mon 15 Jun", content.hero.localDateText)
            assertNull(content.hourly.forecastEndsAt)
        }

    @Test
    fun `seven local dates across the spring DST change`() {
        val retrieved = Instant.parse("2026-03-28T11:00:00Z") // 12:00 on the day before

        val content = content(forecast(retrievedAt = retrieved))

        assertEquals(
            (0L..6L).map { LocalDate.of(2026, 3, 28).plusDays(it) },
            content.daily.days.map { it.date },
        )
        assertEquals(
            listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri"),
            content.daily.days.map { it.weekdayShort },
        )
        assertEquals(24, content.hourly.hours.size)
        // 02:00 does not exist on 29 March.
        assertEquals(
            listOf("00:00", "01:00", "03:00"),
            content.hourly.hours
                .map { it.time }
                .subList(12, 15),
        )
    }

    @Test
    fun `seven local dates across the autumn DST change`() {
        val retrieved = Instant.parse("2026-10-24T10:00:00Z") // 12:00 on the day before

        val content = content(forecast(retrievedAt = retrieved))

        assertEquals(
            (0L..6L).map { LocalDate.of(2026, 10, 24).plusDays(it) },
            content.daily.days.map { it.date },
        )
        assertEquals(24, content.hourly.hours.size)
        // 02:00 happens twice on 25 October; the offset tells the two apart.
        assertEquals(
            listOf("01:00", "02:00 UTC+02:00", "02:00 UTC+01:00", "03:00"),
            content.hourly.hours
                .map { it.time }
                .subList(13, 17),
        )
    }

    @Test
    fun `the precipitation peak in the repeated hour names its offset`() {
        val base = forecast(retrievedAt = Instant.parse("2026-10-24T10:00:00Z"))
        val secondTwoOClock = Instant.parse("2026-10-25T01:00:00Z")
        val hourly = base.hourly.map { if (it.time == secondTwoOClock) hourlyEntry(it.time, precipitationProbability = 90) else it }

        val peak = content(base.copy(hourly = hourly)).hourly.precipitationSummary as PrecipitationSummaryUi.Peak

        assertEquals(secondTwoOClock, peak.hour.instant)
        assertEquals("02:00 UTC+01:00", peak.hour.time)
        assertTrue(peak.hour.isTomorrow)
    }

    @Test
    fun `isTomorrow marks every hour after midnight across normal days, spring DST and autumn DST`() {
        // Normal day: retrieved 14:00 -> 14:00..23:00 are today (10 hours), 00:00..13:00 are tomorrow (14 hours).
        val normalHours = content(forecast()).hourly.hours
        assertEquals(10, normalHours.count { !it.isTomorrow })
        assertEquals(14, normalHours.count { it.isTomorrow })
        assertEquals(1, normalHours.count { it.startsTomorrow })
        assertTrue(normalHours[10].startsTomorrow && normalHours[10].isTomorrow)
        assertTrue(!normalHours[11].startsTomorrow && normalHours[11].isTomorrow)

        // Spring DST (23-hour day on 29 March): retrieved 12:00 on 28 March -> 12 hours today, 12 hours tomorrow (00, 01, 03..12).
        val springBase = forecast(retrievedAt = Instant.parse("2026-03-28T11:00:00Z"))
        val springPeakInstant = Instant.parse("2026-03-29T05:00:00Z") // 07:00 CEST tomorrow
        val springHourly =
            springBase.hourly.map {
                if (it.time == springPeakInstant) hourlyEntry(it.time, precipitationProbability = 85) else it
            }
        val springContent = content(springBase.copy(hourly = springHourly))
        assertEquals(12, springContent.hourly.hours.count { !it.isTomorrow })
        assertEquals(12, springContent.hourly.hours.count { it.isTomorrow })
        val springPeak = springContent.hourly.precipitationSummary as PrecipitationSummaryUi.Peak
        assertEquals("07:00", springPeak.hour.time)
        assertTrue(springPeak.hour.isTomorrow)

        // Autumn DST (25-hour day on 25 October): retrieved 12:00 on 24 October -> 12 hours today, 12 hours tomorrow.
        val autumnContent = content(forecast(retrievedAt = Instant.parse("2026-10-24T10:00:00Z")))
        assertEquals(12, autumnContent.hourly.hours.count { !it.isTomorrow })
        assertEquals(12, autumnContent.hourly.hours.count { it.isTomorrow })
        assertTrue(
            autumnContent.hourly.hours
                .last()
                .isTomorrow,
        )
    }

    @Test
    fun `today is the local date just after local midnight`() {
        val retrieved = Instant.parse("2026-10-24T22:30:00Z") // 00:30 on 25 October

        val content = content(forecast(retrievedAt = retrieved))

        assertEquals(LocalDate.of(2026, 10, 25), content.hero.localDate)
        assertEquals(
            LocalDate.of(2026, 10, 25),
            content.daily.days
                .first()
                .date,
        )
    }

    @Test
    fun `details carry units and raw values`() {
        val details = content(forecast()).details

        assertEquals("62%", details.humidity?.text)
        assertEquals("14 km/h", details.wind?.text)
        assertEquals("31 km/h", details.gusts?.text)
        assertEquals("24.1 km", details.visibility?.text)
        assertEquals(DistanceUnit.KILOMETRES, details.visibility?.unit)
        assertEquals("14:00", details.visibilityAt?.time)
        assertEquals("05:10", details.sunrise?.time)
        assertEquals("20:45", details.sunset?.time)
    }

    @Test
    fun `visibility switches to metres below one kilometre`() {
        val formatter = WeatherFormatter(Locale.UK, Zagreb.timeZone, LocalDate.of(2026, 6, 15))

        assertEquals("850 m", formatter.visibility(Metres(850.2))?.text)
        assertEquals("999 m", formatter.visibility(Metres(999.4))?.text)
        // The unit follows the measured value, not the rounded one.
        assertEquals("1,000 m", formatter.visibility(Metres(999.6))?.text)
        assertEquals(DistanceUnit.METRES, formatter.visibility(Metres(999.6))?.unit)
        assertEquals("1 km", formatter.visibility(Metres(1_000.0))?.text)
        assertEquals(DistanceUnit.KILOMETRES, formatter.visibility(Metres(1_000.0))?.unit)
        assertEquals("10 km", formatter.visibility(Metres(10_000.0))?.text)
        assertEquals("0°C", formatter.temperature(Celsius(-0.4))?.text)
        assertNull(formatter.visibility(null))
    }

    @Test
    fun `numbers follow the locale`() {
        val content = content(forecast(), locale = Locale.GERMANY)

        assertEquals("24,1 km", content.details.visibility?.text)
        assertEquals(
            "Montag",
            content.daily.days
                .first()
                .weekdayName,
        )
    }

    @Test
    fun `Croatian forecast uses a decimal comma and local day and time`() {
        val content = content(forecast(), locale = Locale.forLanguageTag("hr-HR"))

        assertEquals("24,1 km", content.details.visibility?.text)
        assertEquals(
            "ponedjeljak",
            content.daily.days
                .first()
                .weekdayName,
        )
        assertEquals("14:00", content.hero.localTime.time)
    }

    @Test
    fun `a time on another day carries its date`() {
        val content = content(forecast(), now = Retrieved.plusSeconds(86_400))

        assertEquals("15 Jun", content.hero.retrievedAt.date)
        assertNull(content.hero.localTime.date)
    }

    @Test
    fun `range bars share one scale that includes the current temperature`() {
        val base = forecast()
        val daily =
            base.daily.take(3).mapIndexed { index, day ->
                when (index) {
                    0 -> day.copy(temperatureMin = Celsius(20.0), temperatureMax = Celsius(28.0))
                    1 -> day.copy(temperatureMin = Celsius(23.0), temperatureMax = null)
                    else -> day.copy(temperatureMin = Celsius(28.4), temperatureMax = Celsius(28.4))
                }
            }

        val content = content(base.copy(daily = daily))

        // Current temperature 18.4 is the lowest value, 28.4 the highest.
        assertEquals(TemperatureScaleUi(18.4, 28.4), content.daily.scale)
        val (today, missing, flat) = content.daily.days
        assertEquals(0.16f, today.rangeBar!!.start, TOLERANCE)
        assertEquals(0.96f, today.rangeBar.end, TOLERANCE)
        assertEquals(0f, today.currentMarker!!, TOLERANCE)
        assertNull(missing.rangeBar)
        assertNull(missing.high)
        assertNull(missing.currentMarker)
        assertEquals(RangeBarUi(1f, 1f), flat.rangeBar)
    }

    @Test
    fun `a missing hour or date stays as an empty entry, and the list is not padded at the end`() {
        val base = forecast(hours = 10, days = 4)

        val content =
            content(
                base.copy(
                    hourly = base.hourly.filterIndexed { index, _ -> index != 2 },
                    daily = base.daily.filterIndexed { index, _ -> index != 1 },
                ),
            )

        assertEquals(10, content.hourly.hours.size)
        val gap = content.hourly.hours[2]
        assertEquals("16:00", gap.time)
        assertNull(gap.temperature)
        assertNull(gap.precipitationProbability)
        assertEquals("23:00", content.hourly.forecastEndsAt?.time)
        assertNull(content.hourly.precipitationSummary)
        assertEquals(4, content.daily.days.size)
        val emptyDay: DayUi = content.daily.days[1]
        assertEquals(LocalDate.of(2026, 6, 16), emptyDay.date)
        assertNull(emptyDay.low)
        assertNull(emptyDay.condition)
    }

    @Test
    fun `precipitation summary names the earliest peak, or none, or nothing when data is missing`() {
        val base = forecast()

        fun summary(probability: (Int) -> Int?) =
            content(
                base.copy(
                    hourly =
                        base.hourly.mapIndexed { index, hour ->
                            hourlyEntry(hour.time, precipitationProbability = probability(index))
                        },
                ),
            ).hourly.precipitationSummary

        val peak = summary { if (it == 3 || it == 5) 60 else 10 } as PrecipitationSummaryUi.Peak
        assertEquals("60%", peak.probability.text)
        assertEquals("17:00", peak.hour.time)
        assertEquals(PrecipitationSummaryUi.NoneExpected, summary { 0 })
        assertNull(summary { if (it == 7) null else 0 })
        // Hour 24 is outside the window, so its absence does not matter.
        assertEquals(PrecipitationSummaryUi.NoneExpected, summary { if (it >= 24) null else 0 })
    }

    @Test
    fun `an empty forecast renders as missing values`() {
        val content = content(forecast(current = null, hours = 0, days = 0))

        assertNull(content.hero.conditions)
        assertNull(content.hero.high)
        assertTrue(content.hourly.hours.isEmpty())
        assertTrue(content.daily.days.isEmpty())
        assertNull(content.daily.scale)
        assertNull(content.details.sunrise)
    }
}
