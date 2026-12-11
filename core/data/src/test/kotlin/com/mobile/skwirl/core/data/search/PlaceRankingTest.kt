package com.mobile.skwirl.core.data.search

import com.mobile.skwirl.core.data.weather.openmeteo.fixture
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** Recorded provider responses (test resources `openmeteo/geocoding_*.json`), ranked as a user in Croatia sees them. */
class PlaceRankingTest {
    private val zagreb = Coordinates.of(45.815, 15.982)
    private val krkTown = Coordinates.of(45.027, 14.575)

    private fun recorded(name: String): List<GeocodedPlace> =
        requireNotNull(OpenMeteoGeocodingParser().parse(fixture("geocoding_$name.json")).getOrNull()).candidates

    private fun rank(
        candidates: List<GeocodedPlace>,
        query: String,
        near: Coordinates? = null,
        country: String? = null,
        limit: Int = 10,
    ) = rankPlaces(candidates, query, near, country, limit)

    private fun List<Place>.labels() = map { listOfNotNull(it.name, it.region, it.country).joinToString(" | ") }

    private fun place(
        name: String,
        latitude: Double = 45.0,
        longitude: Double = 15.0,
        region: String? = "Region",
        featureCode: String? = "PPL",
        population: Long? = null,
        admin2: String? = null,
        countryCode: String? = "HR",
    ) = GeocodedPlace(
        place = Place(name, ZoneId.of("Europe/Zagreb"), Coordinates.of(latitude, longitude), region, "Croatia"),
        admin2 = admin2,
        countryCode = countryCode,
        featureCode = featureCode,
        population = population,
    )

    @Test
    fun `Biograd puts Biograd na Moru first, not mountains or Bosnian hamlets`() {
        val ranked = rank(recorded("biograd"), "Biograd", near = zagreb, country = "HR")

        assertEquals("Biograd na Moru | Zadar County | Croatia", ranked.labels().first())
        // The Albanian and Montenegrin mountains and the Biogradska Gora park are not places to get weather for.
        assertEquals(listOf("Croatia", "Bosnia and Herzegovina"), ranked.map { it.country }.distinct())
        assertEquals(5, ranked.size)
    }

    @Test
    fun `Biograd na Moru leads by population alone, with no reference point or region`() {
        assertEquals("Biograd na Moru", rank(recorded("biograd"), "Biograd").first().name)
    }

    @Test
    fun `Vrh from Krk puts the Krk village first, and Croatian villages lead from Zagreb`() {
        val fromKrk = rank(recorded("vrh"), "Vrh", near = krkTown, country = "HR")
        assertEquals("Vrh | Primorje-Gorski Kotar County | Croatia", fromKrk.labels().first())

        val fromZagreb = rank(recorded("vrh"), "Vrh", near = zagreb, country = "HR")
        assertEquals(
            listOf(
                "Vrh | Primorje-Gorski Kotar County | Croatia",
                "Vrh | Varaždin County | Croatia",
                "Vrh | Istria County | Croatia",
            ),
            fromZagreb.labels().take(3),
        )
        // Nearby "Vrh nad Želimljami" may outrank a far exact "Vrh"; mountains and other names never show.
        assertTrue(fromZagreb.all { it.name.startsWith("Vrh") })
    }

    @Test
    fun `without a reference point the device region lifts its own places`() {
        val ranked = rank(recorded("vrh"), "Vrh", country = "HR")

        assertEquals(listOf("Croatia", "Croatia", "Croatia"), ranked.take(3).map { it.country })
        // The region is a tie-break, not a filter: Slovenian villages of the same name still follow.
        assertTrue(ranked.drop(3).any { it.country == "Slovenia" })
    }

    @Test
    fun `mountains, peaks, passes and airports are dropped`() {
        val zagrebResults = rank(recorded("zagreb"), "Zagreb", near = zagreb, country = "HR", limit = 100)
        val vrhResults = rank(recorded("vrh"), "Vrh", near = zagreb, country = "HR", limit = 100)

        assertEquals("Zagreb | City of Zagreb | Croatia", zagrebResults.labels().first())
        assertFalse(zagrebResults.any { "Airport" in it.name || it.name == "Zagreb / Maksimir" || it.name == "Zagrebi" })
        // Of 99 candidates, mostly mountains and peaks, only populated places are left.
        val populated = recorded("vrh").filter { it.featureCode?.startsWith("PPL") == true }.map { it.place.coordinates }
        assertTrue(vrhResults.isNotEmpty())
        assertTrue(vrhResults.all { it.coordinates in populated })
    }

    @Test
    fun `places that would read the same are shown once`() {
        val ranked = rank(recorded("zagreb"), "Zagreb", near = zagreb, country = "HR", limit = 100)

        // Two upstream entries, 150 km apart, with no second administrative level to tell them apart.
        assertEquals(1, ranked.count { it.name == "Zagrebiny" })
        assertEquals(ranked.size, ranked.labels().distinct().size)
    }

    @Test
    fun `a place recorded twice collapses to one row`() {
        val ranked =
            rank(
                listOf(
                    place("Selo", latitude = 45.0, longitude = 15.0),
                    place("Selo", latitude = 45.004, longitude = 15.004),
                ),
                "Selo",
            )

        assertEquals(1, ranked.size)
    }

    @Test
    fun `same-name places are told apart by their second administrative level only when needed`() {
        val ranked =
            rank(
                listOf(
                    place("Brdo", region = "Istria County", admin2 = "Town of Buzet", population = 50),
                    place("Brdo", region = "Istria County", admin2 = "Town of Pazin", population = 40),
                    place("Brdo", region = "Zadar County", admin2 = "Town of Nin", population = 30),
                ),
                "Brdo",
            )

        assertEquals(
            listOf(
                "Brdo | Town of Buzet, Istria County | Croatia",
                "Brdo | Town of Pazin, Istria County | Croatia",
                "Brdo | Zadar County | Croatia",
            ),
            ranked.labels(),
        )
    }

    @Test
    fun `settlements and administrative areas are kept, and so is an entry without a feature code`() {
        val ranked =
            rank(
                listOf(
                    place("Kula", region = "A", featureCode = "PPLH"),
                    place("Kula", region = "B", featureCode = "ADM3"),
                    place("Kula", region = "C", featureCode = null),
                    place("Kula", region = "D", featureCode = "ISL"),
                    place("Kula", region = "E", featureCode = "PPLX"),
                    place("Kula", region = "F", featureCode = "ADM1H"),
                ),
                "Kula",
            )

        assertEquals(listOf("B", "C", "E"), ranked.map { it.region })
    }

    @Test
    fun `name match ignores case and accents, and a whole word beats a longer word`() {
        val ranked =
            rank(
                listOf(
                    place("Đakovačka Breznica", population = 1_000),
                    place("Šibenik", population = 1_000),
                    place("Sibenik Breg", population = 1_000),
                    place("Sibeniko", population = 1_000),
                ),
                "sibenik",
            )

        assertEquals(listOf("Šibenik", "Sibenik Breg", "Sibeniko", "Đakovačka Breznica"), ranked.map { it.name })
        assertEquals("Đakovačka Breznica", rank(listOf(place("Đakovačka Breznica")), "dakovacka").single().name)
    }

    @Test
    fun `a capital far away still beats a hamlet next door`() {
        val ranked =
            rank(
                listOf(
                    place("Rim", latitude = 45.37, longitude = 15.08, population = 30),
                    place("Rim", latitude = 41.89, longitude = 12.51, region = "Lazio", population = 2_318_895, countryCode = "IT"),
                ),
                "Rim",
                near = krkTown,
                country = "HR",
            )

        assertEquals("Lazio", ranked.first().region)
    }

    @Test
    fun `at most limit places are returned and equal scores keep provider order`() {
        val candidates = (1..5).map { place("Polje", region = "R$it") }

        assertEquals(listOf("R1", "R2"), rank(candidates, "Polje", limit = 2).map { it.region })
    }
}
