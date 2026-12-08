package com.mobile.skwirl.core.data.search

import com.mobile.skwirl.core.data.weather.openmeteo.fixture
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.WeatherError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId

class OpenMeteoGeocodingParserTest {
    private val parser = OpenMeteoGeocodingParser()

    private fun parse(body: String) = requireNotNull(parser.parse(body).getOrNull()) { "expected success" }

    private fun results(vararg entries: String) = """{"results":[${entries.joinToString(",")}]}"""

    private fun entry(
        name: String = "Springfield",
        latitude: String = "39.8",
        longitude: String = "-89.6",
        timezone: String? = "America/Chicago",
        admin1: String? = "Illinois",
        admin2: String? = null,
        country: String? = "United States",
    ): String {
        val optional =
            listOf("timezone" to timezone, "admin1" to admin1, "admin2" to admin2, "country" to country)
                .mapNotNull { (key, value) -> value?.let { ""","$key":"$it"""" } }
                .joinToString("")
        return """{"name":"$name","latitude":$latitude,"longitude":$longitude$optional}"""
    }

    @Test
    fun `recorded Split response maps every result in provider order`() {
        val parsed = parse(fixture("geocoding_split.json"))

        assertEquals(10, parsed.places.size)
        assertEquals(emptyList<PlaceMappingWarning>(), parsed.warnings)
        assertEquals(
            Place(
                name = "Split",
                timeZone = ZoneId.of("Europe/Zagreb"),
                coordinates = Coordinates.of(43.50891, 16.43915),
                region = "Split-Dalmatia County",
                country = "Croatia",
            ),
            parsed.places.first(),
        )
        // Two "Split Mountain" entries, told apart by their state alone.
        assertEquals(
            listOf("California", "Montana"),
            parsed.places.filter { it.name == "Split Mountain" }.map { it.region },
        )
    }

    @Test
    fun `same-name places are told apart by region and country, adding admin2 only when needed`() {
        val parsed =
            parse(
                results(
                    entry(admin2 = "Sangamon"),
                    entry(admin1 = "Missouri", admin2 = "Greene"),
                    entry(admin1 = "Wisconsin", admin2 = "Dane"),
                    entry(admin1 = "Wisconsin", admin2 = "Marquette"),
                    entry(admin1 = null, country = "New Zealand"),
                ),
            )

        assertEquals(
            listOf("Illinois", "Missouri", "Dane, Wisconsin", "Marquette, Wisconsin", null),
            parsed.places.map { it.region },
        )
        assertEquals("New Zealand", parsed.places.last().country)
    }

    @Test
    fun `country code stands in for a missing country name`() {
        val body =
            """{"results":[{"name":"X","latitude":1,"longitude":2,"timezone":"UTC","country_code":"HR"}]}"""

        val place = parse(body).places.single()

        assertEquals("HR", place.country)
        assertNull(place.region)
    }

    @Test
    fun `a body without results is an empty success`() {
        assertEquals(PlaceSearchResults(emptyList()), parse("""{"generationtime_ms":0.05}"""))
        assertEquals(PlaceSearchResults(emptyList()), parse("""{"results":[]}"""))
    }

    @Test
    fun `unusable entries are skipped with a typed warning`() {
        val parsed =
            parse(
                results(
                    entry(name = "No zone", timezone = null),
                    entry(name = "Bad zone", timezone = "Mars/Olympus_Mons"),
                    entry(name = "Bad latitude", latitude = "91"),
                    entry(name = "Bad longitude", longitude = "181"),
                    """{"name":"No position","timezone":"UTC"}""",
                    entry(name = " "),
                    entry(latitude = "\"north\""),
                    "7",
                    entry(),
                ),
            )

        assertEquals(listOf("Springfield"), parsed.places.map { it.name })
        assertEquals(
            listOf(
                PlaceMappingIssue.INVALID_TIME_ZONE,
                PlaceMappingIssue.INVALID_TIME_ZONE,
                PlaceMappingIssue.INVALID_COORDINATES,
                PlaceMappingIssue.INVALID_COORDINATES,
                PlaceMappingIssue.INVALID_COORDINATES,
                PlaceMappingIssue.MISSING_NAME,
                PlaceMappingIssue.MALFORMED,
                PlaceMappingIssue.MALFORMED,
            ).mapIndexed(::PlaceMappingWarning),
            parsed.warnings,
        )
    }

    @Test
    fun `a response where nothing is usable is a parse error, not an empty result`() {
        val error = parser.parse(results(entry(timezone = null))).errorOrNull()

        assertEquals(WeatherError.Parse("no usable search results"), error)
    }

    @Test
    fun `bodies that are not a search response are parse errors`() {
        val bodies =
            listOf(
                "",
                "{\"results\":",
                "[]",
                "<html>",
                """{"results":{}}""",
                """{"error":true,"reason":"x"}""",
                """{"error":true,"results":[]}""",
            )

        for (body in bodies) {
            assertEquals(body, WeatherError.Parse("malformed search response"), parser.parse(body).errorOrNull())
        }
    }
}
