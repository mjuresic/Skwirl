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

/** Usable places in provider order, plus what had to be left out. */
internal data class PlaceSearchResults(
    val places: List<Place>,
    val warnings: List<PlaceMappingWarning> = emptyList(),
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
 * Parses a `/v1/search` body (ADR-0009, Geocoding). A body without `results` means no match. An entry that cannot
 * become a [Place] is skipped with a warning; if that leaves nothing out of a non-empty list, the response is unusable,
 * so that a changed schema does not look like "no such place".
 *
 * Error details are fixed strings on purpose: serializer messages quote the payload, which echoes the search.
 */
internal class OpenMeteoGeocodingParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(body: String): DomainResult<PlaceSearchResults, WeatherError.Parse> {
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
            DomainResult.Success(PlaceSearchResults(disambiguated(candidates), warnings))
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

    private fun map(entry: JsonElement): DomainResult<Candidate, PlaceMappingIssue> {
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
                DomainResult.Success(Candidate(place, dto.admin2.orNullIfBlank()))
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

    /** Places that would read the same (name, region, country) get the second administrative level in their region. */
    private fun disambiguated(candidates: List<Candidate>): List<Place> {
        val labels = candidates.groupingBy { it.label }.eachCount()
        return candidates.map { candidate ->
            val admin2 = candidate.admin2
            if (admin2 == null || labels.getValue(candidate.label) == 1) {
                candidate.place
            } else {
                val region = listOfNotNull(admin2, candidate.place.region).distinct().joinToString(", ")
                candidate.place.copy(region = region)
            }
        }
    }

    private fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    private fun failure(detail: String) = DomainResult.Failure(WeatherError.Parse(detail))

    private class Candidate(
        val place: Place,
        val admin2: String?,
    ) {
        val label = Triple(place.name, place.region, place.country)
    }
}
