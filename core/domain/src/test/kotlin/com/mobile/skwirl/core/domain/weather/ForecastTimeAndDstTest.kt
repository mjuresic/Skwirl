package com.mobile.skwirl.core.domain.weather

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.time.currentHourBucket
import com.mobile.skwirl.core.domain.time.currentLocalDate
import com.mobile.skwirl.core.domain.time.localCalendarDayDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

class ForecastTimeAndDstTest {
    private val zagrebZone: ZoneId = ZoneId.of("Europe/Zagreb")
    private val newYorkZone: ZoneId = ZoneId.of("America/New_York")
    private val tokyoZone: ZoneId = ZoneId.of("Asia/Tokyo")
    private val kolkataZone: ZoneId = ZoneId.of("Asia/Kolkata")
    private val lordHoweZone: ZoneId = ZoneId.of("Australia/Lord_Howe")

    private val zagreb =
        Place(
            name = "Zagreb",
            region = "City of Zagreb",
            country = "Croatia",
            timeZone = zagrebZone,
            coordinates = Coordinates.of(45.8150, 15.9819),
        )

    private val split =
        Place(
            name = "Split",
            region = "Split-Dalmatia",
            country = "Croatia",
            timeZone = zagrebZone,
            coordinates = Coordinates.of(43.5081, 16.4402),
        )

    @Test
    fun next24HoursStartsAtCurrentHourBucketAndExcludesPastAnd25thHour() {
        val start = Instant.parse("2026-06-15T10:00:00Z")
        val forecast = buildForecast(place = zagreb, hourlyStart = start, hourlyCount = 48)

        val midHourClock = Clock.fixed(Instant.parse("2026-06-15T12:47:30Z"), ZoneOffset.UTC)
        val slice = forecast.next24Hours(midHourClock)

        assertEquals(24, slice.size)
        assertEquals(Instant.parse("2026-06-15T12:00:00Z"), slice.first().time)
        assertEquals(Instant.parse("2026-06-16T11:00:00Z"), slice.last().time)
        assertEquals(Instant.parse("2026-06-15T12:00:00Z"), forecast.currentHourForecast(midHourClock)?.time)
    }

    @Test
    fun next24HoursAtExactEndOfHourStillIncludesCurrentHourBucket() {
        val start = Instant.parse("2026-06-15T12:00:00Z")
        val forecast = buildForecast(place = zagreb, hourlyStart = start, hourlyCount = 30)

        val endOfHourClock = Clock.fixed(Instant.parse("2026-06-15T12:59:59.999Z"), ZoneOffset.UTC)
        val slice = forecast.next24Hours(endOfHourClock)

        assertEquals(24, slice.size)
        assertEquals(Instant.parse("2026-06-15T12:00:00Z"), slice.first().time)
        assertEquals(Instant.parse("2026-06-16T11:00:00Z"), slice.last().time)
    }

    @Test
    fun next24HoursHandlesPartialCoverageInteriorGapAndBeyondCoverageWithoutPadding() {
        val start = Instant.parse("2026-06-15T12:00:00Z")

        val shortForecast = buildForecast(place = zagreb, hourlyStart = start, hourlyCount = 6)
        val clockAt12 = Clock.fixed(Instant.parse("2026-06-15T12:15:00Z"), ZoneOffset.UTC)
        assertEquals(6, shortForecast.next24Hours(clockAt12).size)

        val gappedHours =
            (0 until 30)
                .filter { it != 3 }
                .map { offset -> sampleHourly(start.plus(offset.toLong(), ChronoUnit.HOURS)) }
        val gappedForecast =
            Forecast.create(
                place = zagreb,
                source = WeatherSource.OpenMeteo,
                current = null,
                hourly = gappedHours,
                daily = emptyList(),
                retrievedAt = start,
            )
        val gappedSlice = gappedForecast.next24Hours(clockAt12)
        assertEquals(23, gappedSlice.size)
        assertEquals(Instant.parse("2026-06-16T11:00:00Z"), gappedSlice.last().time)

        val pastClock = Clock.fixed(Instant.parse("2026-06-15T18:00:00Z"), ZoneOffset.UTC)
        assertTrue(shortForecast.next24Hours(pastClock).isEmpty())
        assertNull(shortForecast.currentHourForecast(pastClock))
    }

    @Test
    fun springForwardDstInEuropeZagreb20260329Has23LocalHours() {
        val dstDate = LocalDate.of(2026, 3, 29)
        assertEquals(Duration.ofHours(23), localCalendarDayDuration(dstDate, zagrebZone))

        // Covers 2026-03-28 22:00Z through 2026-03-30 22:00Z (49 UTC hours)
        val forecast = buildForecast(place = zagreb, hourlyStart = Instant.parse("2026-03-28T22:00:00Z"), hourlyCount = 49)
        val byDate = forecast.hourlyByLocalDate()

        val dstHours = byDate.getValue(dstDate)
        assertEquals(23, dstHours.size)
        assertEquals(dstHours, forecast.hourlyForLocalDate(dstDate))

        val localHours = dstHours.map { it.time.atZone(zagrebZone).hour }
        assertEquals((0..1) + (3..23), localHours)

        // 24 real elapsed hours starting at 00:00+01 (2026-03-28T23:00Z) reaches 2026-03-30 00:00+02 (2026-03-29T22:00Z)
        val midnightClock = Clock.fixed(Instant.parse("2026-03-28T23:05:00Z"), ZoneOffset.UTC)
        val next24 = forecast.next24Hours(midnightClock)
        assertEquals(24, next24.size)
        assertEquals(Instant.parse("2026-03-28T23:00:00Z"), next24.first().time)
        assertEquals(Instant.parse("2026-03-29T22:00:00Z"), next24.last().time)
        assertEquals(
            LocalDate.of(2026, 3, 30),
            next24
                .last()
                .time
                .atZone(zagrebZone)
                .toLocalDate(),
        )
        assertEquals(
            0,
            next24
                .last()
                .time
                .atZone(zagrebZone)
                .hour,
        )
    }

    @Test
    fun fallBackDstInEuropeZagreb20261025Has25LocalHoursAndDisambiguatesRepeated0200() {
        val dstDate = LocalDate.of(2026, 10, 25)
        assertEquals(Duration.ofHours(25), localCalendarDayDuration(dstDate, zagrebZone))

        // Covers 2026-10-24 21:00Z through 2026-10-26 21:00Z (49 UTC hours)
        val forecast = buildForecast(place = zagreb, hourlyStart = Instant.parse("2026-10-24T21:00:00Z"), hourlyCount = 49)
        val dstHours = forecast.hourlyByLocalDate().getValue(dstDate)

        assertEquals(25, dstHours.size)
        val localHours = dstHours.map { it.time.atZone(zagrebZone).hour }
        assertEquals((0..2) + (2..23), localHours)

        // Verify the two 02:00 entries are distinct UTC instants with offsets +02:00 and +01:00
        val twoAmEntries = dstHours.filter { it.time.atZone(zagrebZone).hour == 2 }
        assertEquals(2, twoAmEntries.size)
        assertEquals(Instant.parse("2026-10-25T00:00:00Z"), twoAmEntries[0].time)
        assertEquals(ZoneOffset.ofHours(2), twoAmEntries[0].time.atZone(zagrebZone).offset)
        assertEquals(Instant.parse("2026-10-25T01:00:00Z"), twoAmEntries[1].time)
        assertEquals(ZoneOffset.ofHours(1), twoAmEntries[1].time.atZone(zagrebZone).offset)

        // Slicing during first 02:30+02 vs second 02:30+01 preserves the exact active offset
        val firstOverlapClock = Clock.fixed(Instant.parse("2026-10-25T00:30:00Z"), ZoneOffset.UTC)
        val secondOverlapClock = Clock.fixed(Instant.parse("2026-10-25T01:30:00Z"), ZoneOffset.UTC)

        assertEquals(
            Instant.parse("2026-10-25T00:00:00Z"),
            forecast.next24Hours(firstOverlapClock).first().time,
        )
        assertEquals(
            Instant.parse("2026-10-25T01:00:00Z"),
            forecast.next24Hours(secondOverlapClock).first().time,
        )
    }

    @Test
    fun localCalendarDayDurationPreservesFractionalHalfHourDstTransitions() {
        // Australia/Lord_Howe shifts by 30 minutes: fall-back on 2026-04-05 (24h30m), spring-forward on 2026-10-04 (23h30m)
        assertEquals(
            Duration.ofHours(24).plusMinutes(30),
            localCalendarDayDuration(LocalDate.of(2026, 4, 5), lordHoweZone),
        )
        assertEquals(
            Duration.ofHours(23).plusMinutes(30),
            localCalendarDayDuration(LocalDate.of(2026, 10, 4), lordHoweZone),
        )
    }

    @Test
    fun differingTimeZonesProduceDifferentLocalDatesAndUpcomingDailySlicesForSameClockInstant() {
        // 2026-06-15T22:30Z = 2026-06-15 18:30 in New York, 2026-06-16 07:30 in Tokyo
        val clock = Clock.fixed(Instant.parse("2026-06-15T22:30:00Z"), ZoneOffset.UTC)
        assertEquals(LocalDate.of(2026, 6, 15), clock.currentLocalDate(newYorkZone))
        assertEquals(LocalDate.of(2026, 6, 16), clock.currentLocalDate(tokyoZone))

        val newYork =
            Place(
                name = "New York",
                region = "New York",
                country = "United States",
                timeZone = newYorkZone,
                coordinates = Coordinates.of(40.7128, -74.0060),
            )
        val tokyo =
            Place(
                name = "Tokyo",
                country = "Japan",
                timeZone = tokyoZone,
                coordinates = Coordinates.of(35.6762, 139.6503),
            )

        val hourlyStart = Instant.parse("2026-06-15T21:00:00Z")
        val dailyDates = (0L..8L).map { LocalDate.of(2026, 6, 14).plusDays(it) }
        val nyForecast = buildForecast(place = newYork, hourlyStart = hourlyStart, hourlyCount = 6, dailyDates = dailyDates)
        val tokyoForecast = buildForecast(place = tokyo, hourlyStart = hourlyStart, hourlyCount = 6, dailyDates = dailyDates)

        // Same 6 UTC hours (21:00Z..02:00Z) all fall on June 15 in New York, but June 16 in Tokyo
        assertEquals(setOf(LocalDate.of(2026, 6, 15)), nyForecast.hourlyByLocalDate().keys)
        assertEquals(setOf(LocalDate.of(2026, 6, 16)), tokyoForecast.hourlyByLocalDate().keys)

        // Upcoming daily drops past local dates and stays within [today, today + maxDays)
        val nyUpcoming = nyForecast.upcomingDaily(clock)
        val tokyoUpcoming = tokyoForecast.upcomingDaily(clock)
        assertEquals(7, nyUpcoming.size)
        assertEquals(LocalDate.of(2026, 6, 15), nyUpcoming.first().date)
        assertEquals(LocalDate.of(2026, 6, 21), nyUpcoming.last().date)
        assertEquals(7, tokyoUpcoming.size)
        assertEquals(LocalDate.of(2026, 6, 16), tokyoUpcoming.first().date)
        assertEquals(LocalDate.of(2026, 6, 22), tokyoUpcoming.last().date)
        assertEquals(dailyDates.associateBy { it }, nyForecast.dailyByLocalDate().mapValues { it.key })
    }

    @Test
    fun upcomingDailyFiltersToHalfOpenRangeAndDoesNotPullPastHorizonOnInteriorGap() {
        val today = LocalDate.of(2026, 6, 15)
        val clock = Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneOffset.UTC)
        // Omit 2026-06-17 (interior gap) and include 2026-06-22 (just past [Jun 15, Jun 22))
        val datesWithGap =
            listOf(
                LocalDate.of(2026, 6, 14),
                today,
                LocalDate.of(2026, 6, 16),
                LocalDate.of(2026, 6, 18),
                LocalDate.of(2026, 6, 19),
                LocalDate.of(2026, 6, 20),
                LocalDate.of(2026, 6, 21),
                LocalDate.of(2026, 6, 22),
            )
        val forecast = buildForecast(place = zagreb, hourlyStart = clock.instant(), hourlyCount = 2, dailyDates = datesWithGap)

        val upcoming = forecast.upcomingDaily(clock, maxDays = 7)
        assertEquals(
            listOf(
                LocalDate.of(2026, 6, 15),
                LocalDate.of(2026, 6, 16),
                LocalDate.of(2026, 6, 18),
                LocalDate.of(2026, 6, 19),
                LocalDate.of(2026, 6, 20),
                LocalDate.of(2026, 6, 21),
            ),
            upcoming.map { it.date },
        )
    }

    @Test
    fun halfHourOffsetTimeZoneTruncatesToLocalHourBucket() {
        // 2026-06-15T12:45:00Z is 18:15+05:30 in Asia/Kolkata -> bucket start is 18:00+05:30 = 12:30:00Z
        val clock = Clock.fixed(Instant.parse("2026-06-15T12:45:00Z"), ZoneOffset.UTC)
        assertEquals(Instant.parse("2026-06-15T12:30:00Z"), clock.currentHourBucket(kolkataZone))
    }

    @Test
    fun forecastDefensivelyCopiesMutableListsOnConstructCreateAndCopy() {
        val t0 = Instant.parse("2026-06-15T12:00:00Z")
        val t1 = Instant.parse("2026-06-15T13:00:00Z")
        val t2 = Instant.parse("2026-06-15T14:00:00Z")
        val day0 = LocalDate.of(2026, 6, 15)
        val day1 = LocalDate.of(2026, 6, 16)

        val mutableHourly = mutableListOf(sampleHourly(t0), sampleHourly(t1))
        val mutableDaily = mutableListOf(sampleDaily(day0))

        val forecast =
            Forecast.create(
                place = zagreb,
                source = WeatherSource.OpenMeteo,
                retrievedAt = t0,
                hourly = mutableHourly,
                daily = mutableDaily,
            )

        mutableHourly.add(sampleHourly(t2))
        mutableHourly.removeAt(0)
        mutableDaily.clear()

        assertEquals(listOf(t0, t1), forecast.hourly.map { it.time })
        assertEquals(ForecastCoverage(t0, t1), forecast.coverage)
        assertEquals(listOf(day0), forecast.daily.map { it.date })

        val copyHourly = mutableListOf(sampleHourly(t1), sampleHourly(t2))
        val copyDaily = mutableListOf(sampleDaily(day0), sampleDaily(day1))
        val copied = forecast.copy(hourly = copyHourly, daily = copyDaily)

        copyHourly.clear()
        copyDaily.clear()

        assertEquals(listOf(t1, t2), copied.hourly.map { it.time })
        assertEquals(ForecastCoverage(t1, t2), copied.coverage)
        assertEquals(listOf(day0, day1), copied.daily.map { it.date })

        assertThrows(UnsupportedOperationException::class.java) {
            @Suppress("UNCHECKED_CAST")
            (forecast.hourly as MutableList<HourlyForecast>).add(sampleHourly(t2))
        }
        assertThrows(UnsupportedOperationException::class.java) {
            @Suppress("UNCHECKED_CAST")
            (forecast.daily as MutableList<DailyForecast>).clear()
        }
    }

    @Test
    fun forecastEnforcesOrderingCoverageAndSnapshotInvariants() {
        val t0 = Instant.parse("2026-06-15T12:00:00Z")
        val t1 = Instant.parse("2026-06-15T13:00:00Z")
        val clock = Clock.fixed(t0, ZoneOffset.UTC)

        val emptyForecast =
            Forecast.create(
                place = zagreb,
                source = WeatherSource.OpenMeteo,
                current = null,
                hourly = emptyList(),
                daily = emptyList(),
                retrievedAt = t0,
            )
        assertNull(emptyForecast.coverage)

        val validForecast = buildForecast(place = zagreb, hourlyStart = t0, hourlyCount = 2)
        assertEquals(ForecastCoverage(t0, t1), validForecast.coverage)

        // Duplicate/descending hourly timestamps rejected
        assertThrows(IllegalArgumentException::class.java) {
            Forecast.create(
                place = zagreb,
                source = WeatherSource.OpenMeteo,
                current = null,
                hourly = listOf(sampleHourly(t1), sampleHourly(t0)),
                daily = emptyList(),
                retrievedAt = t0,
            )
        }

        // Duplicate/descending daily dates rejected
        val day = LocalDate.of(2026, 6, 15)
        assertThrows(IllegalArgumentException::class.java) {
            Forecast.create(
                place = zagreb,
                source = WeatherSource.OpenMeteo,
                current = null,
                hourly = emptyList(),
                daily = listOf(sampleDaily(day), sampleDaily(day)),
                retrievedAt = t0,
            )
        }

        // Expiry before retrieval rejected
        assertThrows(IllegalArgumentException::class.java) {
            Forecast(
                place = zagreb,
                source = WeatherSource.OpenMeteo,
                retrievedAt = t1,
                currentExpiresAt = t0,
                forecastExpiresAt = t1,
            )
        }

        // Snapshot invariant: freshness must match forecast presence
        assertThrows(IllegalArgumentException::class.java) {
            ForecastSnapshot(place = zagreb, forecast = validForecast, freshness = null)
        }

        // Snapshot failures can be reported to diagnostics without exposing either place.
        val mismatch =
            assertThrows(IllegalArgumentException::class.java) {
                ForecastSnapshot(
                    place = split,
                    forecast = validForecast,
                    freshness = validForecast.evaluateFreshness(clock),
                )
            }
        assertEquals("Forecast place must match snapshot place", mismatch.message)
    }

    private fun buildForecast(
        place: Place,
        hourlyStart: Instant,
        hourlyCount: Int,
        dailyDates: List<LocalDate> = emptyList(),
    ): Forecast =
        Forecast.create(
            place = place,
            source = WeatherSource.OpenMeteo,
            current = null,
            hourly = (0 until hourlyCount).map { sampleHourly(hourlyStart.plus(it.toLong(), ChronoUnit.HOURS)) },
            daily = dailyDates.map(::sampleDaily),
            retrievedAt = hourlyStart,
        )

    private fun sampleHourly(time: Instant): HourlyForecast =
        HourlyForecast(
            time = time,
            temperature = Celsius(18.0),
            precipitationProbability = Percent(10),
            precipitation = Millimetres(0.0),
            rain = Millimetres(0.0),
            snowfall = Centimetres(0.0),
            visibility = Metres(10_000.0),
            windSpeed = KmPerHour(12.0),
            windGusts = KmPerHour(20.0),
            condition = WeatherCondition.Known.PARTLY_CLOUDY,
        )

    private fun sampleDaily(date: LocalDate): DailyForecast =
        DailyForecast(
            date = date,
            temperatureMax = Celsius(22.0),
            temperatureMin = Celsius(11.0),
            precipitationProbabilityMax = Percent(20),
            condition = WeatherCondition.Known.MAINLY_CLEAR,
            sunrise = null,
            sunset = null,
        )
}
