package com.mobile.skwirl.core.data.weather.openmeteo

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Wire format of one location in a `/v1/forecast` response with `timeformat=unixtime`. Everything is optional so that a
// partial payload decodes and the mapper decides what is usable. Measurements are read as Double so that an integer
// variable sent as `93.0` does not fail the whole response.

@Serializable
internal data class ForecastResponseDto(
    @SerialName("utc_offset_seconds") val utcOffsetSeconds: Int? = null,
    @SerialName("location_id") val locationId: Int? = null,
    val current: CurrentDto? = null,
    val hourly: HourlyDto? = null,
    val daily: DailyDto? = null,
)

@Serializable
internal data class CurrentDto(
    val time: Long? = null,
    @SerialName("temperature_2m") val temperature: Double? = null,
    @SerialName("apparent_temperature") val apparentTemperature: Double? = null,
    @SerialName("relative_humidity_2m") val relativeHumidity: Double? = null,
    val precipitation: Double? = null,
    @SerialName("weather_code") val weatherCode: Double? = null,
    @SerialName("wind_speed_10m") val windSpeed: Double? = null,
    @SerialName("wind_gusts_10m") val windGusts: Double? = null,
)

@Serializable
internal data class HourlyDto(
    val time: List<Long?>? = null,
    @SerialName("temperature_2m") val temperature: List<Double?>? = null,
    @SerialName("apparent_temperature") val apparentTemperature: List<Double?>? = null,
    @SerialName("relative_humidity_2m") val relativeHumidity: List<Double?>? = null,
    @SerialName("precipitation_probability") val precipitationProbability: List<Double?>? = null,
    val precipitation: List<Double?>? = null,
    val rain: List<Double?>? = null,
    val snowfall: List<Double?>? = null,
    val visibility: List<Double?>? = null,
    @SerialName("wind_speed_10m") val windSpeed: List<Double?>? = null,
    @SerialName("wind_gusts_10m") val windGusts: List<Double?>? = null,
    @SerialName("weather_code") val weatherCode: List<Double?>? = null,
)

@Serializable
internal data class DailyDto(
    val time: List<Long?>? = null,
    @SerialName("weather_code") val weatherCode: List<Double?>? = null,
    @SerialName("temperature_2m_max") val temperatureMax: List<Double?>? = null,
    @SerialName("temperature_2m_min") val temperatureMin: List<Double?>? = null,
    @SerialName("precipitation_probability_max") val precipitationProbabilityMax: List<Double?>? = null,
    val sunrise: List<Long?>? = null,
    val sunset: List<Long?>? = null,
)
