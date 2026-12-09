package com.mobile.skwirl.core.data.weather.openmeteo

import com.mobile.skwirl.core.data.weather.RemoteForecast
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import java.time.Instant

internal typealias HourlyLocationResult = DomainResult<List<HourlyForecast>, WeatherError.Parse>

/**
 * Parses a `/v1/forecast` body: a single object for one location, an array in request order for several.
 *
 * Error details are fixed strings on purpose: serializer messages quote the payload, which contains coordinates.
 */
internal class OpenMeteoForecastParser(
    private val mapper: OpenMeteoForecastMapper,
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Results are in the order of [places], which must be the order the coordinates were requested in. */
    fun parse(
        body: String,
        places: List<Place>,
        retrievedAt: Instant,
    ): DomainResult<List<RemoteForecast>, WeatherError.Parse> {
        val locations = decode(body)
        return when {
            locations == null -> failure("malformed forecast response")
            !matchesRequest(locations, places.size) -> failure("forecast locations do not match the request")
            else -> mapAll(locations, places, retrievedAt)
        }
    }

    /** A valid request index stays associated even when that location has no usable hourly values. */
    fun parseHourly(
        body: String,
        requested: Int,
    ): DomainResult<List<HourlyLocationResult>, WeatherError.Parse> {
        val locations = decode(body)
        return when {
            locations == null -> failure("malformed forecast response")
            !matchesRequest(locations, requested) -> failure("forecast locations do not match the request")
            else -> DomainResult.Success(locations.map(::mapHourlyLocation))
        }
    }

    private fun mapHourlyLocation(dto: ForecastResponseDto): HourlyLocationResult {
        val hours = mapper.mapHourly(dto.hourly, mutableListOf())
        return if (hours.any { it.hasWeatherValue() }) {
            DomainResult.Success(hours)
        } else {
            failure("no usable hourly forecast data")
        }
    }

    /** Every entry carries its request index as `location_id`, except that the first may omit it. */
    private fun matchesRequest(
        locations: List<ForecastResponseDto>,
        requested: Int,
    ): Boolean =
        locations.size == requested &&
            locations.withIndex().all { (index, dto) ->
                dto.locationId == index || (index == 0 && dto.locationId == null)
            }

    private fun mapAll(
        locations: List<ForecastResponseDto>,
        places: List<Place>,
        retrievedAt: Instant,
    ): DomainResult<List<RemoteForecast>, WeatherError.Parse> {
        val forecasts = locations.zip(places).mapNotNull { (dto, place) -> mapper.map(dto, place, retrievedAt) }
        return if (forecasts.size == places.size) {
            DomainResult.Success(forecasts)
        } else {
            failure("no usable forecast data")
        }
    }

    private fun decode(body: String): List<ForecastResponseDto>? =
        try {
            when (val root = json.parseToJsonElement(body)) {
                is JsonObject -> listOf(decodeLocation(root))
                is JsonArray -> root.map(::decodeLocation)
                else -> null
            }
        } catch (expected: IllegalArgumentException) {
            // SerializationException is an IllegalArgumentException. Its message is deliberately not propagated.
            null
        }

    private fun decodeLocation(element: JsonElement): ForecastResponseDto = json.decodeFromJsonElement(element)

    private fun failure(detail: String) = DomainResult.Failure(WeatherError.Parse(detail))
}
