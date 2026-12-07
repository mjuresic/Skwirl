package com.mobile.skwirl.core.domain.weather

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

class ForecastFreshnessTest {
    private val split =
        Place(
            name = "Split",
            region = "Split-Dalmatia",
            country = "Croatia",
            timeZone = ZoneId.of("Europe/Zagreb"),
            coordinates = Coordinates.of(43.5081, 16.4402),
        )

    private val retrievedAt: Instant = Instant.parse("2026-06-15T12:00:00Z")

    private fun forecastWithCurrent(includeCurrent: Boolean): Forecast =
        Forecast.create(
            place = split,
            source = WeatherSource.OpenMeteo,
            current =
                if (includeCurrent) {
                    CurrentConditions(
                        validAt = retrievedAt,
                        temperature = Celsius(24.0),
                        apparentTemperature = Celsius(25.0),
                        relativeHumidity = Percent(55),
                        precipitation = Millimetres(0.0),
                        condition = WeatherCondition.Known.CLEAR_SKY,
                        windSpeed = KmPerHour(14.0),
                        windGusts = KmPerHour(22.0),
                    )
                } else {
                    null
                },
            hourly = (0 until 6).map { hour -> sampleHourly(retrievedAt.plus(hour.toLong(), ChronoUnit.HOURS)) },
            daily = emptyList(),
            retrievedAt = retrievedAt,
        )

    @Test
    fun defaultPolicyStalenessBoundariesAt15And60Minutes() {
        val forecast = forecastWithCurrent(includeCurrent = true)

        // Just before 15 minutes -> fresh
        val before15 = forecast.evaluateFreshness(clockAt("2026-06-15T12:14:59.999Z"))
        assertFalse(before15.isCurrentStale)
        assertFalse(before15.isForecastStale)
        assertFalse(before15.isStale)
        assertFalse(before15.isBeyondCoverage)

        // Exactly 15 minutes -> current stale, forecast still fresh
        val at15 = forecast.evaluateFreshness(clockAt("2026-06-15T12:15:00Z"))
        assertEquals(Duration.ofMinutes(15), at15.age)
        assertTrue(at15.isCurrentStale)
        assertFalse(at15.isForecastStale)
        assertTrue(at15.isStale)

        // Just before 60 minutes -> current stale, forecast still fresh
        val before60 = forecast.evaluateFreshness(clockAt("2026-06-15T12:59:59.999Z"))
        assertTrue(before60.isCurrentStale)
        assertFalse(before60.isForecastStale)
        assertTrue(before60.isStale)

        // Exactly 60 minutes -> both current and forecast stale
        val at60 = forecast.evaluateFreshness(clockAt("2026-06-15T13:00:00Z"))
        assertEquals(Duration.ofMinutes(60), at60.age)
        assertTrue(at60.isCurrentStale)
        assertTrue(at60.isForecastStale)
        assertTrue(at60.isStale)
    }

    @Test
    fun missingCurrentBlockUses60MinuteForecastRuleForDisplayStaleness() {
        val forecast = forecastWithCurrent(includeCurrent = false)

        val at15 = forecast.evaluateFreshness(clockAt("2026-06-15T12:15:00Z"))
        assertFalse(at15.isCurrentStale)
        assertFalse(at15.isForecastStale)
        assertFalse(at15.isStale)

        val at60 = forecast.evaluateFreshness(clockAt("2026-06-15T13:00:00Z"))
        assertFalse(at60.isCurrentStale)
        assertTrue(at60.isForecastStale)
        assertTrue(at60.isStale)
    }

    @Test
    fun customFreshnessPolicyOverridesStoredThresholds() {
        val forecast = forecastWithCurrent(includeCurrent = true)
        val custom = FreshnessPolicy(currentMaxAge = Duration.ofMinutes(5), forecastMaxAge = Duration.ofMinutes(30))

        val at4m59s = forecast.evaluateFreshness(clockAt("2026-06-15T12:04:59Z"), policy = custom)
        assertFalse(at4m59s.isCurrentStale)
        assertFalse(at4m59s.isForecastStale)

        val at5m = forecast.evaluateFreshness(clockAt("2026-06-15T12:05:00Z"), policy = custom)
        assertTrue(at5m.isCurrentStale)
        assertFalse(at5m.isForecastStale)

        val at30m = forecast.evaluateFreshness(clockAt("2026-06-15T12:30:00Z"), policy = custom)
        assertTrue(at30m.isCurrentStale)
        assertTrue(at30m.isForecastStale)
    }

    @Test
    fun backwardClockSkewClampsAgeToZeroAndRemainsFresh() {
        val forecast = forecastWithCurrent(includeCurrent = true)
        val skewed = forecast.evaluateFreshness(clockAt("2026-06-15T11:55:00Z"))

        assertEquals(Duration.ZERO, skewed.age)
        assertFalse(skewed.isCurrentStale)
        assertFalse(skewed.isForecastStale)
        assertTrue(skewed.isBeyondCoverage)
    }

    @Test
    fun beyondCoverageFlipsWhenCurrentHourPassesLastCoveredHour() {
        val forecast = forecastWithCurrent(includeCurrent = true)

        // Hourly covers 12:00Z..17:00Z; at 17:59:59Z bucket is 17:00Z (still covered)
        assertFalse(forecast.evaluateFreshness(clockAt("2026-06-15T17:59:59Z")).isBeyondCoverage)

        // At 18:00:00Z bucket is 18:00Z (beyond coverage)
        assertTrue(forecast.evaluateFreshness(clockAt("2026-06-15T18:00:00Z")).isBeyondCoverage)
    }

    @Test
    fun interiorHourlyGapReportsBeyondCoverageConsistentWithCurrentHourForecast() {
        val t10 = Instant.parse("2026-06-15T10:00:00Z")
        val t12 = Instant.parse("2026-06-15T12:00:00Z")
        val gapped =
            Forecast.create(
                place = split,
                source = WeatherSource.OpenMeteo,
                retrievedAt = t10,
                hourly = listOf(sampleHourly(t10), sampleHourly(t12)),
            )

        val gapClock = clockAt("2026-06-15T11:30:00Z")
        assertNull(gapped.currentHourForecast(gapClock))
        assertTrue(gapped.evaluateFreshness(gapClock).isBeyondCoverage)

        assertFalse(gapped.evaluateFreshness(clockAt("2026-06-15T10:30:00Z")).isBeyondCoverage)
        assertFalse(gapped.evaluateFreshness(clockAt("2026-06-15T12:30:00Z")).isBeyondCoverage)
    }

    @Test
    fun evaluateFreshnessReadsClockOnceEvenAcrossHourBoundary() {
        val forecast = forecastWithCurrent(includeCurrent = true)
        val steppingClock =
            SteppingClock(
                listOf(
                    Instant.parse("2026-06-15T17:59:59.999Z"),
                    Instant.parse("2026-06-15T18:00:00.000Z"),
                ),
            )

        val freshness = forecast.evaluateFreshness(steppingClock)

        assertEquals(1, steppingClock.reads)
        assertEquals(Instant.parse("2026-06-15T17:59:59.999Z"), freshness.evaluatedAt)
        assertFalse(freshness.isBeyondCoverage)
    }

    @Test
    fun freshnessPolicyRejectsZeroOrNegativeDurations() {
        assertThrows(IllegalArgumentException::class.java) {
            FreshnessPolicy(currentMaxAge = Duration.ZERO)
        }
        assertThrows(IllegalArgumentException::class.java) {
            FreshnessPolicy(forecastMaxAge = Duration.ofMinutes(-1))
        }
    }

    private fun sampleHourly(time: Instant): HourlyForecast =
        HourlyForecast(
            time = time,
            temperature = Celsius(24.0),
            precipitationProbability = Percent(0),
            precipitation = Millimetres(0.0),
            rain = Millimetres(0.0),
            snowfall = Centimetres(0.0),
            visibility = Metres(10_000.0),
            windSpeed = KmPerHour(14.0),
            windGusts = KmPerHour(22.0),
            condition = WeatherCondition.Known.CLEAR_SKY,
        )

    private fun clockAt(isoInstant: String): Clock = Clock.fixed(Instant.parse(isoInstant), ZoneOffset.UTC)

    private class SteppingClock(
        private val instants: List<Instant>,
        private val zoneId: ZoneId = ZoneOffset.UTC,
    ) : Clock() {
        var reads: Int = 0
            private set

        override fun getZone(): ZoneId = zoneId

        override fun withZone(zone: ZoneId): Clock = SteppingClock(instants, zone)

        override fun instant(): Instant {
            val index = reads.coerceAtMost(instants.lastIndex)
            reads++
            return instants[index]
        }
    }
}
