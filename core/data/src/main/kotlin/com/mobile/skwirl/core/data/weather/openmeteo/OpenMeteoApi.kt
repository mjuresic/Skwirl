package com.mobile.skwirl.core.data.weather.openmeteo

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.QueryMap
import java.math.BigDecimal
import java.time.ZoneId
import java.time.ZoneOffset

internal interface OpenMeteoApi {
    /** The raw body is parsed by [OpenMeteoForecastParser] because the root is an object or an array. */
    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") latitude: String,
        @Query("longitude") longitude: String,
        @Query("timezone") timezone: String,
        @QueryMap fields: Map<String, String>,
    ): Response<ResponseBody>

    /** No variables, so the answer is only metadata; with `timezone=auto` it names the zone at the coordinates. */
    @GET("v1/forecast")
    suspend fun metadata(
        @Query("latitude") latitude: String,
        @Query("longitude") longitude: String,
        @Query("timezone") timezone: String = "auto",
    ): Response<ResponseBody>
}

/** The fixed part of a forecast request: variables, explicit units and time format (ADR-0009). */
internal object OpenMeteoRequest {
    /** Today plus seven days, so seven local days remain after cached data crosses midnight. */
    private const val FORECAST_DAYS = 8

    private val currentVariables =
        listOf(
            "temperature_2m",
            "apparent_temperature",
            "relative_humidity_2m",
            "precipitation",
            "weather_code",
            "wind_speed_10m",
            "wind_gusts_10m",
        )

    private val hourlyVariables =
        listOf(
            "temperature_2m",
            "apparent_temperature",
            "relative_humidity_2m",
            "precipitation_probability",
            "precipitation",
            "rain",
            "snowfall",
            "visibility",
            "wind_speed_10m",
            "wind_gusts_10m",
            "weather_code",
        )

    private val dailyVariables =
        listOf(
            "weather_code",
            "temperature_2m_max",
            "temperature_2m_min",
            "precipitation_probability_max",
            "sunrise",
            "sunset",
        )

    private val unitsAndTimeFormat =
        mapOf(
            "temperature_unit" to "celsius",
            "wind_speed_unit" to "kmh",
            "precipitation_unit" to "mm",
            "timeformat" to "unixtime",
        )

    val fields: Map<String, String> =
        unitsAndTimeFormat +
            mapOf(
                "current" to currentVariables.joinToString(","),
                "hourly" to hourlyVariables.joinToString(","),
                "daily" to dailyVariables.joinToString(","),
                "forecast_days" to FORECAST_DAYS.toString(),
            )

    private val routeHourlyVariables = hourlyVariables - setOf("apparent_temperature", "relative_humidity_2m")

    fun routeFields(days: Int): Map<String, String> =
        unitsAndTimeFormat + mapOf("hourly" to routeHourlyVariables.joinToString(","), "forecast_days" to days.toString())

    /** Never scientific notation, which `Double.toString` uses for values close to zero. */
    fun coordinate(degrees: Double): String = BigDecimal.valueOf(degrees).toPlainString()

    /**
     * Open-Meteo takes time zone database names. A bare offset is not one, so the provider is then asked to resolve the
     * zone from the coordinates.
     */
    fun timezone(zone: ZoneId): String =
        when {
            zone == ZoneOffset.UTC -> "GMT"
            zone.id in ZoneId.getAvailableZoneIds() -> zone.id
            else -> "auto"
        }
}
