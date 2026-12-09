package com.mobile.skwirl.core.data.weather.openmeteo

import com.mobile.skwirl.core.data.weather.ForecastBlock
import com.mobile.skwirl.core.data.weather.MappingIssue
import com.mobile.skwirl.core.data.weather.MappingWarning
import com.mobile.skwirl.core.data.weather.RemoteForecast
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.FreshnessPolicy
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Metres
import com.mobile.skwirl.core.domain.weather.Millimetres
import com.mobile.skwirl.core.domain.weather.Percent
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class OpenMeteoForecastParserTest {
    private val parser = OpenMeteoForecastParser(OpenMeteoForecastMapper(FreshnessPolicy.Default))

    private fun parse(
        body: String,
        places: List<Place> = listOf(zagreb),
    ) = parser.parse(body, places, retrievedAt)

    private fun parseSingle(body: String): RemoteForecast {
        val result = parse(body)
        assertTrue("expected success, was $result", result is DomainResult.Success)
        return (result as DomainResult.Success).value.single()
    }

    private fun assertParseError(
        body: String,
        places: List<Place> = listOf(zagreb),
    ) {
        val error = parse(body, places).errorOrNull()
        assertTrue("body <$body> expected Parse error, was $error", error is WeatherError.Parse)
    }

    @Test
    fun `hourly batch keeps unusable location in its original slot`() {
        val locations = checkNotNull(parser.parseHourly(fixture("synthetic_route_partial.json"), requested = 2).getOrNull())
        assertTrue(locations[0].errorOrNull() is WeatherError.Parse)
        val hours = checkNotNull(locations[1].getOrNull())
        assertEquals(Celsius(8.0), hours.first().temperature)
        assertNull(hours.first().visibility)
        assertEquals(Metres(1000.0), hours.last().visibility)
    }

    @Test
    fun `hourly batch rejects unexpected IDs and location counts`() {
        val body = fixture("synthetic_route_partial.json")
        val wrongId = body.replace("\"location_id\": 1", "\"location_id\": 2")
        assertTrue(parser.parseHourly(wrongId, requested = 2).isFailure)
        assertTrue(parser.parseHourly(body, requested = 1).isFailure)
    }

    @Test
    fun `recorded response uses the units the mapper assumes`() {
        val root = Json.parseToJsonElement(fixture("forecast_zagreb.json")).jsonObject

        fun units(block: String) = root.getValue(block).jsonObject.mapValues { it.value.jsonPrimitive.content }

        val hourly = units("hourly_units")
        assertEquals("unixtime", hourly["time"])
        assertEquals("°C", hourly["temperature_2m"])
        assertEquals("km/h", hourly["wind_speed_10m"])
        assertEquals("mm", hourly["precipitation"])
        assertEquals("mm", hourly["rain"])
        assertEquals("cm", hourly["snowfall"])
        assertEquals("m", hourly["visibility"])
        assertEquals("%", hourly["relative_humidity_2m"])
        assertEquals("unixtime", units("daily_units")["sunrise"])
    }

    @Test
    fun `recorded response maps current conditions with units and instant`() {
        val remote = parseSingle(fixture("forecast_zagreb.json"))
        val current = requireNotNull(remote.forecast.current)

        assertEquals(Instant.parse("2026-12-07T20:30:00Z"), current.validAt)
        assertEquals(Celsius(-2.0), current.temperature)
        assertEquals(Celsius(-4.7), current.apparentTemperature)
        assertEquals(Percent(93), current.relativeHumidity)
        assertEquals(Millimetres(0.0), current.precipitation)
        assertEquals(WeatherCondition.Known.CLEAR_SKY, current.condition)
        assertEquals(KmPerHour(1.6), current.windSpeed)
        assertEquals(KmPerHour(3.2), current.windGusts)
        assertNull(current.visibility)
        assertEquals(emptyList<MappingWarning>(), remote.warnings)
    }

    @Test
    fun `recorded response maps hourly series, metadata and freshness`() {
        val forecast = parseSingle(fixture("forecast_zagreb.json")).forecast

        assertEquals(zagreb, forecast.place)
        assertEquals(WeatherSource.OpenMeteo, forecast.source)
        assertEquals(retrievedAt, forecast.retrievedAt)
        assertEquals(FreshnessPolicy.Default.currentExpiresAt(retrievedAt), forecast.currentExpiresAt)
        assertEquals(FreshnessPolicy.Default.forecastExpiresAt(retrievedAt), forecast.forecastExpiresAt)
        assertEquals(8 * 24, forecast.hourly.size)
        val first = forecast.hourly.first()
        assertEquals(Instant.parse("2026-12-06T23:00:00Z"), first.time)
        assertEquals(Celsius(-2.9), first.temperature)
        assertEquals(Celsius(-6.1), first.apparentTemperature)
        assertEquals(Percent(86), first.relativeHumidity)
        assertEquals(Percent(0), first.precipitationProbability)
        assertEquals(Metres(18920.0), first.visibility)
        assertEquals(KmPerHour(3.1), first.windSpeed)
        assertEquals(KmPerHour(5.8), first.windGusts)
        assertEquals(WeatherCondition.Known.OVERCAST, first.condition)
    }

    @Test
    fun `recorded response maps daily rows to local dates with sunrise and sunset instants`() {
        val daily = parseSingle(fixture("forecast_zagreb.json")).forecast.daily

        assertEquals((7..14).map { LocalDate.of(2026, 12, it) }, daily.map { it.date })
        val today = daily.first()
        assertEquals(Celsius(1.5), today.temperatureMax)
        assertEquals(Celsius(-4.1), today.temperatureMin)
        assertEquals(Percent(0), today.precipitationProbabilityMax)
        assertEquals(WeatherCondition.Known.OVERCAST, today.condition)
        assertEquals(Instant.ofEpochSecond(1_796_624_592), today.sunrise)
        assertEquals(Instant.ofEpochSecond(1_796_656_292), today.sunset)
    }

    @Test
    fun `recorded multi location array is associated by request order`() {
        val result = parse(fixture("forecast_zagreb_split.json"), listOf(zagreb, split))

        val forecasts = requireNotNull(result.getOrNull()).map { it.forecast }
        assertEquals(listOf(zagreb, split), forecasts.map { it.place })
        assertEquals(listOf(Celsius(-2.0), Celsius(8.6)), forecasts.map { it.current?.temperature })
    }

    @Test
    fun `location count or order that does not match the request is a parse error`() {
        val body = fixture("forecast_zagreb_split.json")
        val reordered = body.replace("\"location_id\":1", "\"location_id\":0")

        assertTrue("fixture must contain location_id", reordered != body)
        assertParseError(body, listOf(zagreb))
        assertParseError(fixture("forecast_zagreb.json"), listOf(zagreb, split))
        assertParseError(reordered, listOf(zagreb, split))
    }

    @Test
    fun `a later location without its location_id is a parse error`() {
        val body = fixture("forecast_zagreb_split.json")
        val withoutSecondId = body.replace("\"location_id\":1,", "")

        assertTrue("fixture must contain location_id", withoutSecondId != body)
        assertParseError(withoutSecondId, listOf(zagreb, split))
    }

    @Test
    fun `timestamps without any weather value are not a forecast`() {
        val current = """"current":{"time":1800000000}"""
        val hourly = """"hourly":{"time":[1800000000,1800003600],"temperature_2m":[null,null]}"""
        val daily = """"utc_offset_seconds":0,"daily":{"time":[1800000000],"sunrise":[1800020000],"sunset":[1800050000]}"""

        for (body in listOf("{$current}", "{$hourly}", "{$daily}", "{$current,$hourly,$daily}")) {
            assertEquals(WeatherError.Parse("no usable forecast data"), parse(body).errorOrNull())
        }
    }

    @Test
    fun `a single genuine zero measurement makes a partial response usable`() {
        val current = parseSingle("""{"current":{"time":1800000000,"precipitation":0.0}}""").forecast
        val hourly =
            parseSingle("""{"hourly":{"time":[1800000000,1800003600],"precipitation":[null,0.0]}}""").forecast
        val daily =
            parseSingle("""{"utc_offset_seconds":0,"daily":{"time":[1800000000],"temperature_2m_min":[0.0]}}""").forecast

        assertEquals(Millimetres(0.0), current.current?.precipitation)
        assertEquals(listOf(null, Millimetres(0.0)), hourly.hourly.map { it.precipitation })
        assertEquals(Celsius(0.0), daily.daily.single().temperatureMin)
    }

    @Test
    fun `percentages are range checked before rounding`() {
        val hourly =
            parseSingle(
                """{"hourly":{"time":[3600,7200,10800,14400],"relative_humidity_2m":[-0.4,100.4,0.0,100.0],""" +
                    """"precipitation_probability":[-0.4,100.4,0.0,100.0]}}""",
            ).forecast.hourly

        val expected = listOf(null, null, Percent(0), Percent(100))
        assertEquals(expected, hourly.map { it.relativeHumidity })
        assertEquals(expected, hourly.map { it.precipitationProbability })
    }

    @Test
    fun `nulls and absent variables stay null and are never zero`() {
        val remote = parseSingle(fixture("synthetic_nulls.json"))
        val forecast = remote.forecast

        val current = requireNotNull(forecast.current)
        assertNull(current.temperature)
        assertNull(current.relativeHumidity)
        assertNull(current.condition)
        assertNull(current.precipitation)
        val emptyHour = forecast.hourly[0]
        assertNull(emptyHour.temperature)
        assertNull(emptyHour.precipitation)
        assertNull(emptyHour.precipitationProbability)
        assertNull(emptyHour.condition)
        assertNull(emptyHour.visibility)
        assertEquals(Celsius(1.5), forecast.hourly[1].temperature)
        assertEquals(Millimetres(0.0), forecast.hourly[1].precipitation)
        val day = forecast.daily.single()
        assertNull(day.temperatureMax)
        assertNull(day.condition)
        assertNull(day.sunrise)
        assertNull(day.sunset)
        assertTrue(MappingWarning(ForecastBlock.HOURLY, MappingIssue.SERIES_MISSING, "visibility") in remote.warnings)
        assertTrue(MappingWarning(ForecastBlock.DAILY, MappingIssue.SERIES_MISSING, "sunrise") in remote.warnings)
    }

    @Test
    fun `unknown weather codes are preserved and impossible values are dropped`() {
        val forecast = parseSingle(fixture("synthetic_unknown_code.json")).forecast

        val current = requireNotNull(forecast.current)
        assertEquals(WeatherCondition.Unknown(42), current.condition)
        assertNull(current.relativeHumidity)
        assertNull(current.windSpeed)
        val hour = forecast.hourly.single()
        assertEquals(WeatherCondition.Unknown(4), hour.condition)
        assertNull(hour.precipitationProbability)
        assertNull(hour.visibility)
    }

    @Test
    fun `mismatched arrays drop only the affected series and record a warning`() {
        val remote = parseSingle(fixture("synthetic_mismatched_arrays.json"))
        val forecast = remote.forecast

        assertEquals(3, forecast.hourly.size)
        assertTrue(forecast.hourly.all { it.temperature == null && it.condition == null })
        assertEquals(listOf(Celsius(0.0), Celsius(1.0), Celsius(2.0)), forecast.hourly.map { it.apparentTemperature })
        assertTrue(forecast.daily.all { it.temperatureMax == null })
        assertEquals(listOf(Celsius(-1.0), Celsius(-2.0)), forecast.daily.map { it.temperatureMin })
        val mismatched =
            remote.warnings
                .filter { it.issue == MappingIssue.SERIES_LENGTH_MISMATCH }
                .map { it.block to it.field }
        assertEquals(
            setOf(
                ForecastBlock.HOURLY to "temperature_2m",
                ForecastBlock.HOURLY to "weather_code",
                ForecastBlock.DAILY to "temperature_2m_max",
            ),
            mismatched.toSet(),
        )
    }

    @Test
    fun `unusable time axis drops the whole block`() {
        val axes = listOf("[]", "[7200, 3600]", "[3600, 3600]", "[3600, null]", "[9223372036854775807]", "null")
        for (axis in axes) {
            val remote =
                parseSingle("""{"current":{"time":3600,"temperature_2m":1.0},"hourly":{"time":$axis,"temperature_2m":[1.0,2.0]}}""")

            assertTrue("axis $axis", remote.forecast.hourly.isEmpty())
            assertTrue(
                "axis $axis",
                MappingWarning(ForecastBlock.HOURLY, MappingIssue.INVALID_TIME_AXIS, "time") in remote.warnings,
            )
        }
    }

    @Test
    fun `daily rows need a utc offset and distinct dates`() {
        val withoutOffset = parseSingle("""{"current":{"time":3600,"temperature_2m":1.0},"daily":{"time":[3600]}}""")
        val sameDay =
            parseSingle(
                """{"current":{"time":3600,"temperature_2m":1.0},"utc_offset_seconds":0,"daily":{"time":[3600,7200]}}""",
            )

        assertTrue(withoutOffset.forecast.daily.isEmpty())
        assertTrue(
            MappingWarning(ForecastBlock.DAILY, MappingIssue.INVALID_TIME_AXIS, "utc_offset_seconds") in
                withoutOffset.warnings,
        )
        assertTrue(sameDay.forecast.daily.isEmpty())
    }

    @Test
    fun `current block without a time is dropped with a warning`() {
        val remote = parseSingle("""{"current":{"temperature_2m":3.0},"hourly":{"time":[3600],"temperature_2m":[3.0]}}""")

        assertNull(remote.forecast.current)
        assertTrue(MappingWarning(ForecastBlock.CURRENT, MappingIssue.INVALID_TIME_AXIS, "time") in remote.warnings)
        assertTrue(MappingWarning(ForecastBlock.DAILY, MappingIssue.BLOCK_MISSING) in remote.warnings)
    }

    @Test
    fun `daily dates survive a DST change inside the forecast range`() {
        val daily = parseSingle(fixture("synthetic_dst_fall_back.json")).forecast.daily

        assertEquals((24..27).map { LocalDate.of(2026, 10, it) }, daily.map { it.date })
    }

    @Test
    fun `polar day and night placeholders are not reported as sunrise or sunset`() {
        val daily = parseSingle(fixture("synthetic_polar.json")).forecast.daily

        assertNull(daily[0].sunrise)
        assertNull(daily[0].sunset)
        assertNull(daily[1].sunrise)
        assertNull(daily[1].sunset)
        assertEquals(Instant.parse("2026-01-12T00:00:00Z"), daily[2].sunrise)
        assertEquals(Instant.parse("2026-01-12T01:00:00Z"), daily[2].sunset)
    }

    @Test
    fun `malformed or empty payloads are parse errors`() {
        val bodies =
            listOf(
                "",
                "not json",
                "<html></html>",
                """{"current":""",
                "[]",
                "42",
                "{}",
                """{"error":true,"reason":"x"}""",
                """{"hourly":{"time":"soon"}}""",
                "[1,2]",
            )
        for (body in bodies) {
            assertParseError(body)
        }
    }

    @Test
    fun `parse errors never carry payload content`() {
        val error = parse("""{"latitude":45.815,"hourly":{"time":"45.815"}}""").errorOrNull()

        assertTrue(error is WeatherError.Parse)
        assertTrue("45.815" !in error.toString())
    }
}
