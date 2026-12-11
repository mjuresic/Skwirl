package com.mobile.skwirl.core.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Centimetres
import com.mobile.skwirl.core.domain.weather.CurrentConditions
import com.mobile.skwirl.core.domain.weather.DailyForecast
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Metres
import com.mobile.skwirl.core.domain.weather.Millimetres
import com.mobile.skwirl.core.domain.weather.Percent
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherSource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal object ForecastCacheTestFixtures {
    val baseInstant: Instant = Instant.parse("2026-06-15T12:00:00Z")
    val zagrebZone: ZoneId = ZoneId.of("Europe/Zagreb")
    const val UNKNOWN_WMO_CODE: Int = 42

    val zagreb: Place =
        Place(
            name = "Zagreb",
            timeZone = zagrebZone,
            coordinates = Coordinates.of(45.8150, 15.9819),
            region = "City of Zagreb",
            country = "Croatia",
        )

    fun createInMemoryDatabase(): SkwirlWeatherDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Room
            .inMemoryDatabaseBuilder(context, SkwirlWeatherDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    fun rawRowCount(
        database: SkwirlWeatherDatabase,
        table: String,
    ): Int =
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    fun city(
        name: String,
        lat: Double,
        lon: Double,
        zone: ZoneId = zagrebZone,
    ): Place = Place(name = name, timeZone = zone, coordinates = Coordinates.of(lat, lon))

    fun sampleForecast(
        place: Place = zagreb,
        retrievedAt: Instant = baseInstant,
        hours: Int = 6,
        days: Int = 3,
        baseTemp: Double = 18.5,
    ): Forecast {
        val firstHour = retrievedAt.truncatedTo(ChronoUnit.HOURS)
        val firstDay = retrievedAt.atZone(place.timeZone).toLocalDate()
        val hourly =
            (0 until hours).map { offset ->
                HourlyForecast(
                    time = firstHour.plus(offset.toLong(), ChronoUnit.HOURS),
                    temperature = Celsius(baseTemp + offset),
                    precipitationProbability = Percent((offset * 10) % 100),
                    precipitation = Millimetres(offset * 0.2),
                    rain = Millimetres(offset * 0.1),
                    snowfall = Centimetres(0.0),
                    visibility = Metres(10_000.0 - offset * 100.0),
                    windSpeed = KmPerHour(12.5 + offset),
                    windGusts = KmPerHour(22.0 + offset),
                    condition =
                        if (offset == 1) {
                            WeatherCondition.Unknown(UNKNOWN_WMO_CODE)
                        } else {
                            WeatherCondition.Known.PARTLY_CLOUDY
                        },
                    apparentTemperature = Celsius(baseTemp + offset - 0.5),
                    relativeHumidity = Percent(65),
                )
            }
        val daily =
            (0 until days).map { offset ->
                val date = firstDay.plusDays(offset.toLong())
                DailyForecast(
                    date = date,
                    temperatureMax = Celsius(baseTemp + 5.0 + offset),
                    temperatureMin = Celsius(baseTemp - 4.0 + offset),
                    precipitationProbabilityMax = Percent(40),
                    condition = WeatherCondition.Known.MAINLY_CLEAR,
                    sunrise = date.atTime(5, 15).atZone(place.timeZone).toInstant(),
                    sunset = date.atTime(20, 45).atZone(place.timeZone).toInstant(),
                )
            }
        return Forecast.create(
            place = place,
            source = WeatherSource.OpenMeteo,
            retrievedAt = retrievedAt,
            current =
                CurrentConditions(
                    validAt = retrievedAt,
                    temperature = Celsius(baseTemp),
                    apparentTemperature = Celsius(baseTemp - 1.0),
                    relativeHumidity = Percent(62),
                    precipitation = Millimetres(0.0),
                    condition = WeatherCondition.Known.CLEAR_SKY,
                    windSpeed = KmPerHour(11.0),
                    windGusts = KmPerHour(19.5),
                    visibility = Metres(15_000.0),
                ),
            hourly = hourly,
            daily = daily,
        )
    }

    fun allNullsForecast(
        place: Place,
        retrievedAt: Instant = baseInstant,
    ): Forecast =
        Forecast.create(
            place = place,
            source = WeatherSource.OpenMeteo,
            retrievedAt = retrievedAt,
            current =
                CurrentConditions(
                    validAt = retrievedAt,
                    temperature = null,
                    apparentTemperature = null,
                    relativeHumidity = null,
                    precipitation = null,
                    condition = null,
                    windSpeed = null,
                    windGusts = null,
                    visibility = null,
                ),
            hourly =
                listOf(
                    HourlyForecast(
                        time = retrievedAt,
                        temperature = null,
                        precipitationProbability = null,
                        precipitation = null,
                        rain = null,
                        snowfall = null,
                        visibility = null,
                        windSpeed = null,
                        windGusts = null,
                        condition = null,
                        apparentTemperature = null,
                        relativeHumidity = null,
                    ),
                ),
            daily =
                listOf(
                    DailyForecast(
                        date = LocalDate.of(2026, 6, 15),
                        temperatureMax = null,
                        temperatureMin = null,
                        precipitationProbabilityMax = null,
                        condition = null,
                        sunrise = null,
                        sunset = null,
                    ),
                ),
        )

    fun hourlyRow(
        time: Instant,
        tempC: Double,
    ): HourlyForecast =
        HourlyForecast(
            time = time,
            temperature = Celsius(tempC),
            precipitationProbability = Percent(20),
            precipitation = Millimetres(0.0),
            rain = Millimetres(0.0),
            snowfall = Centimetres(0.0),
            visibility = Metres(10_000.0),
            windSpeed = KmPerHour(10.0),
            windGusts = KmPerHour(15.0),
            condition = WeatherCondition.Known.CLEAR_SKY,
        )

    fun dailyRow(date: LocalDate): DailyForecast =
        DailyForecast(
            date = date,
            temperatureMax = Celsius(18.0),
            temperatureMin = Celsius(7.0),
            precipitationProbabilityMax = Percent(10),
            condition = WeatherCondition.Known.CLEAR_SKY,
            sunrise = null,
            sunset = null,
        )
}
