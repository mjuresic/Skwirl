package com.mobile.skwirl.core.data.search

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import java.time.DateTimeException
import java.time.ZoneId

/** Ranked places, plus what the parser had to leave out. */
internal data class PlaceSearchResults(
    val places: List<Place>,
    val warnings: List<PlaceMappingWarning> = emptyList(),
)

/** Usable entries in provider order, plus what had to be left out. */
internal data class GeocodingResults(
    val candidates: List<GeocodedPlace>,
    val warnings: List<PlaceMappingWarning> = emptyList(),
)

/**
 * One usable provider entry: the [place] as shown (its region is `admin1`) and what [rankPlaces] needs besides.
 *
 * @property countryCode ISO 3166-1 alpha-2, such as `HR`.
 * @property featureCode GeoNames feature code, such as `PPL` or `MT`.
 */
internal data class GeocodedPlace(
    val place: Place,
    val admin2: String? = null,
    val countryCode: String? = null,
    val featureCode: String? = null,
    val population: Long? = null,
)

internal enum class PlaceMappingIssue {
    /** The entry was not an object of the expected types. */
    MALFORMED,
    MISSING_NAME,
    INVALID_COORDINATES,
    INVALID_TIME_ZONE,
}

/** One skipped entry. It holds a position, never a value, so it is safe to log. */
internal data class PlaceMappingWarning(
    val resultIndex: Int,
    val issue: PlaceMappingIssue,
)

/**
 * Parses a `/v1/search` body (ADR-0009, Geocoding) into candidates in provider order; [rankPlaces] orders and labels
 * them. A body without `results` means no match. An entry that cannot become a [Place] is skipped with a warning; if
 * that leaves nothing out of a non-empty list, the response is unusable, so that a changed schema does not look like
 * "no such place".
 *
 * Error details are fixed strings on purpose: serializer messages quote the payload, which echoes the search.
 */
internal class OpenMeteoGeocodingParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(body: String): DomainResult<GeocodingResults, WeatherError.Parse> {
        val entries = entries(body) ?: return failure("malformed search response")
        val warnings = mutableListOf<PlaceMappingWarning>()
        val candidates =
            entries.mapIndexedNotNull { index, entry ->
                when (val mapped = map(entry)) {
                    is DomainResult.Success -> {
                        mapped.value
                    }

                    is DomainResult.Failure -> {
                        warnings += PlaceMappingWarning(index, mapped.error)
                        null
                    }
                }
            }
        return if (candidates.isEmpty() && entries.isNotEmpty()) {
            failure("no usable search results")
        } else {
            DomainResult.Success(GeocodingResults(candidates, warnings))
        }
    }

    /** `null` when the body is not a search response. */
    private fun entries(body: String): List<JsonElement>? {
        val root =
            try {
                json.parseToJsonElement(body) as? JsonObject
            } catch (expected: IllegalArgumentException) {
                // SerializationException is an IllegalArgumentException. Its message is deliberately not propagated.
                null
            }
        val isError = (root?.get("error") as? JsonPrimitive)?.booleanOrNull == true
        // An error envelope is never a search result, even if it also carries a `results` field.
        if (root == null || isError) return null
        return when (val results = root["results"]) {
            null, JsonNull -> emptyList()
            is JsonArray -> results
            else -> null
        }
    }

    private fun map(entry: JsonElement): DomainResult<GeocodedPlace, PlaceMappingIssue> {
        val dto =
            try {
                json.decodeFromJsonElement<GeocodingResultDto>(entry)
            } catch (expected: IllegalArgumentException) {
                return DomainResult.Failure(PlaceMappingIssue.MALFORMED)
            }
        val name = dto.name.orNullIfBlank()
        val coordinates = coordinates(dto.latitude, dto.longitude)
        val zone = zone(dto.timezone)
        return when {
            name == null -> {
                DomainResult.Failure(PlaceMappingIssue.MISSING_NAME)
            }

            coordinates == null -> {
                DomainResult.Failure(PlaceMappingIssue.INVALID_COORDINATES)
            }

            zone == null -> {
                DomainResult.Failure(PlaceMappingIssue.INVALID_TIME_ZONE)
            }

            else -> {
                val place =
                    Place(
                        name = name,
                        timeZone = zone,
                        coordinates = coordinates,
                        region = dto.admin1.orNullIfBlank(),
                        country = dto.country.orNullIfBlank() ?: dto.countryCode.orNullIfBlank(),
                    )
                DomainResult.Success(
                    GeocodedPlace(
                        place = place,
                        admin2 = dto.admin2.orNullIfBlank(),
                        countryCode = dto.countryCode.orNullIfBlank(),
                        featureCode = dto.featureCode.orNullIfBlank(),
                        population = dto.population,
                    ),
                )
            }
        }
    }

    private fun coordinates(
        latitude: Double?,
        longitude: Double?,
    ): Coordinates? =
        if (latitude == null || longitude == null) {
            null
        } else {
            Coordinates.create(latitude, longitude).getOrNull()
        }

    private fun zone(id: String?): ZoneId? =
        try {
            id.orNullIfBlank()?.let(ZoneId::of)
        } catch (expected: DateTimeException) {
            null
        }

    private fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    private fun failure(detail: String) = DomainResult.Failure(WeatherError.Parse(detail))
}
