package com.mobile.skwirl.core.data.weather.openmeteo

import com.mobile.skwirl.core.data.weather.ForecastBlock
import com.mobile.skwirl.core.data.weather.MappingIssue
import com.mobile.skwirl.core.data.weather.MappingWarning
import com.mobile.skwirl.core.data.weather.RemoteForecast
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Centimetres
import com.mobile.skwirl.core.domain.weather.CurrentConditions
import com.mobile.skwirl.core.domain.weather.DailyForecast
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.FreshnessPolicy
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Metres
import com.mobile.skwirl.core.domain.weather.Millimetres
import com.mobile.skwirl.core.domain.weather.WeatherSource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val validUtcOffsets = ZoneOffset.MIN.totalSeconds..ZoneOffset.MAX.totalSeconds

/**
 * Maps one decoded location to a domain [Forecast]. Missing values stay `null`; nothing is padded, truncated or
 * defaulted, and every drop is recorded as a [MappingWarning].
 */
internal class OpenMeteoForecastMapper(
    private val freshnessPolicy: FreshnessPolicy,
) {
    /**
     * Returns `null` when the payload holds no weather value at all: timestamps and sun times alone are not a forecast,
     * and must not replace one. Individual gaps in an otherwise usable payload are kept.
     */
    fun map(
        dto: ForecastResponseDto,
        place: Place,
        retrievedAt: Instant,
    ): RemoteForecast? {
        val warnings = mutableListOf<MappingWarning>()
        val current = mapCurrent(dto.current, warnings)
        val hourly = mapHourly(dto.hourly, warnings)
        val daily = mapDaily(dto.daily, dto.utcOffsetSeconds, warnings)
        val hasWeather =
            current?.hasWeatherValue() == true ||
                hourly.any { it.hasWeatherValue() } ||
                daily.any { it.hasWeatherValue() }
        if (!hasWeather) return null
        val forecast =
            Forecast.create(
                place = place,
                source = WeatherSource.OpenMeteo,
                retrievedAt = retrievedAt,
                current = current,
                hourly = hourly,
                daily = daily,
                policy = freshnessPolicy,
            )
        return RemoteForecast(forecast, warnings.toList())
    }

    private fun mapCurrent(
        dto: CurrentDto?,
        warnings: MutableList<MappingWarning>,
    ): CurrentConditions? {
        val validAt = instantOrNull(dto?.time)
        if (dto == null || validAt == null) {
            warnings +=
                if (dto == null) {
                    MappingWarning(ForecastBlock.CURRENT, MappingIssue.BLOCK_MISSING)
                } else {
                    MappingWarning(ForecastBlock.CURRENT, MappingIssue.INVALID_TIME_AXIS, "time")
                }
            return null
        }
        return CurrentConditions(
            validAt = validAt,
            temperature = Celsius.orNull(dto.temperature),
            apparentTemperature = Celsius.orNull(dto.apparentTemperature),
            relativeHumidity = percentOrNull(dto.relativeHumidity),
            precipitation = Millimetres.orNull(dto.precipitation),
            condition = conditionOrNull(dto.weatherCode),
            windSpeed = KmPerHour.orNull(dto.windSpeed),
            windGusts = KmPerHour.orNull(dto.windGusts),
        )
    }

    internal fun mapHourly(
        dto: HourlyDto?,
        warnings: MutableList<MappingWarning>,
    ): List<HourlyForecast> {
        if (dto == null) warnings += MappingWarning(ForecastBlock.HOURLY, MappingIssue.BLOCK_MISSING)
        val times = dto?.let { timeAxis(ForecastBlock.HOURLY, it.time, warnings) }
        return if (dto == null || times == null) emptyList() else hourlyRows(dto, times, warnings)
    }

    private fun hourlyRows(
        dto: HourlyDto,
        times: List<Long>,
        warnings: MutableList<MappingWarning>,
    ): List<HourlyForecast> {
        val series = SeriesReader(ForecastBlock.HOURLY, times.size, warnings)
        val temperature = series.read("temperature_2m", dto.temperature)
        val apparentTemperature = series.read("apparent_temperature", dto.apparentTemperature)
        val relativeHumidity = series.read("relative_humidity_2m", dto.relativeHumidity)
        val precipitationProbability = series.read("precipitation_probability", dto.precipitationProbability)
        val precipitation = series.read("precipitation", dto.precipitation)
        val rain = series.read("rain", dto.rain)
        val snowfall = series.read("snowfall", dto.snowfall)
        val visibility = series.read("visibility", dto.visibility)
        val windSpeed = series.read("wind_speed_10m", dto.windSpeed)
        val windGusts = series.read("wind_gusts_10m", dto.windGusts)
        val weatherCode = series.read("weather_code", dto.weatherCode)
        return times.mapIndexed { index, time ->
            HourlyForecast(
                time = Instant.ofEpochSecond(time),
                temperature = Celsius.orNull(temperature[index]),
                precipitationProbability = percentOrNull(precipitationProbability[index]),
                precipitation = Millimetres.orNull(precipitation[index]),
                rain = Millimetres.orNull(rain[index]),
                snowfall = Centimetres.orNull(snowfall[index]),
                visibility = Metres.orNull(visibility[index]),
                windSpeed = KmPerHour.orNull(windSpeed[index]),
                windGusts = KmPerHour.orNull(windGusts[index]),
                condition = conditionOrNull(weatherCode[index]),
                apparentTemperature = Celsius.orNull(apparentTemperature[index]),
                relativeHumidity = percentOrNull(relativeHumidity[index]),
            )
        }
    }

    private fun mapDaily(
        dto: DailyDto?,
        utcOffsetSeconds: Int?,
        warnings: MutableList<MappingWarning>,
    ): List<DailyForecast> {
        if (dto == null) warnings += MappingWarning(ForecastBlock.DAILY, MappingIssue.BLOCK_MISSING)
        val times = dto?.let { timeAxis(ForecastBlock.DAILY, it.time, warnings) }
        val dates = times?.let { localDates(it, utcOffsetSeconds, warnings) }
        return if (dto == null || times == null || dates == null) emptyList() else dailyRows(dto, times, dates, warnings)
    }

    private fun dailyRows(
        dto: DailyDto,
        times: List<Long>,
        dates: List<LocalDate>,
        warnings: MutableList<MappingWarning>,
    ): List<DailyForecast> {
        val series = SeriesReader(ForecastBlock.DAILY, times.size, warnings)
        val weatherCode = series.read("weather_code", dto.weatherCode)
        val temperatureMax = series.read("temperature_2m_max", dto.temperatureMax)
        val temperatureMin = series.read("temperature_2m_min", dto.temperatureMin)
        val precipitationProbability = series.read("precipitation_probability_max", dto.precipitationProbabilityMax)
        val sunrise = series.read("sunrise", dto.sunrise)
        val sunset = series.read("sunset", dto.sunset)
        return times.mapIndexed { index, dayStart ->
            val sunUpAllDayOrNever = isSunPlaceholder(dayStart, sunrise[index], sunset[index])
            DailyForecast(
                date = dates[index],
                temperatureMax = Celsius.orNull(temperatureMax[index]),
                temperatureMin = Celsius.orNull(temperatureMin[index]),
                precipitationProbabilityMax = percentOrNull(precipitationProbability[index]),
                condition = conditionOrNull(weatherCode[index]),
                sunrise = if (sunUpAllDayOrNever) null else instantOrNull(sunrise[index]),
                sunset = if (sunUpAllDayOrNever) null else instantOrNull(sunset[index]),
            )
        }
    }

    /**
     * The provider labels days with the one UTC offset valid at request time, even past a DST change, so the calendar
     * date must be read with that offset and not through the place's zone rules.
     */
    private fun localDates(
        times: List<Long>,
        utcOffsetSeconds: Int?,
        warnings: MutableList<MappingWarning>,
    ): List<LocalDate>? {
        val offset = utcOffsetSeconds?.takeIf { it in validUtcOffsets }
        val dates = offset?.let { times.map { time -> LocalDate.ofEpochDay(Math.floorDiv(time + it, SECONDS_PER_DAY)) } }
        val ascending = dates?.zipWithNext()?.all { (previous, next) -> previous.isBefore(next) } == true
        if (!ascending) {
            val field = if (offset == null) "utc_offset_seconds" else "time"
            warnings += MappingWarning(ForecastBlock.DAILY, MappingIssue.INVALID_TIME_AXIS, field)
        }
        return dates.takeIf { ascending }
    }

    private fun timeAxis(
        block: ForecastBlock,
        time: List<Long?>?,
        warnings: MutableList<MappingWarning>,
    ): List<Long>? {
        val axis = time.orEmpty().filterNotNull()
        val usable =
            axis.isNotEmpty() &&
                axis.size == time?.size &&
                axis.all { it in validEpochSeconds } &&
                axis.zipWithNext().all { (previous, next) -> previous < next }
        if (!usable) warnings += MappingWarning(block, MappingIssue.INVALID_TIME_AXIS, "time")
        return axis.takeIf { usable }
    }

    /** Returns a list of exactly [size] entries, so indexing it with the time axis can never go out of bounds. */
    private class SeriesReader(
        private val block: ForecastBlock,
        private val size: Int,
        private val warnings: MutableList<MappingWarning>,
    ) {
        fun <T : Any> read(
            field: String,
            values: List<T?>?,
        ): List<T?> {
            if (values != null && values.size == size) return values
            val issue = if (values == null) MappingIssue.SERIES_MISSING else MappingIssue.SERIES_LENGTH_MISMATCH
            warnings += MappingWarning(block, issue, field)
            return List(size) { null }
        }
    }
}
