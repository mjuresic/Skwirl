// Fixture places for previews, captures and tests; public city-centre coordinates, never the user's.
@file:Suppress("MagicNumber")

package com.mobile.skwirl.feature.weather.search.ui

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.search.PlaceSearchContent
import com.mobile.skwirl.feature.weather.search.PlaceSearchUiState
import com.mobile.skwirl.feature.weather.search.toSearchItems
import java.time.ZoneId

/** Every search state for previews and the visual review (SCREENS.md §2). */
internal object SearchSamples {
    private val zagrebZone = ZoneId.of("Europe/Zagreb")

    private fun place(
        name: String,
        latitude: Double,
        longitude: Double,
        region: String?,
        country: String?,
    ) = Place(name, zagrebZone, Coordinates.of(latitude, longitude), region, country)

    val krkTown = place("Krk", 45.027, 14.575, "Primorje-Gorski Kotar", "Croatia")
    val krkIsland = place("Krk", 45.080, 14.610, "Primorje-Gorski Kotar, Island of Krk", "Croatia")
    val krka = place("Krka", 43.803, 15.966, "Šibenik-Knin", "Croatia")
    val split = place("Split", 43.508, 16.440, "Split-Dalmatia", "Croatia")
    val rijeka = place("Rijeka", 45.327, 14.442, "Primorje-Gorski Kotar", "Croatia")
    val cakovec = place("Čakovec", 46.384, 16.434, "Međimurje", "Croatia")

    private val krkResults = listOf(krkTown, krkIsland, krka).toSearchItems()
    private val recents = listOf(split, rijeka, cakovec).toSearchItems()

    val idle = PlaceSearchUiState(query = "", content = PlaceSearchContent.Idle)
    val recent = PlaceSearchUiState(query = "", content = PlaceSearchContent.Recent(recents), recentSearches = recents)
    val results = PlaceSearchUiState(query = "Krk", content = PlaceSearchContent.Results("Krk", krkResults), recentSearches = recents)
    val loadingWithPrevious =
        PlaceSearchUiState(
            query = "Krka",
            content = PlaceSearchContent.Loading("Krka", previousResults = krkResults),
            recentSearches = recents,
        )
    val loading = PlaceSearchUiState(query = "Kr", content = PlaceSearchContent.Loading("Kr"))
    val empty = PlaceSearchUiState(query = "Krzz", content = PlaceSearchContent.Empty("Krzz"), recentSearches = recents)
    val offline =
        PlaceSearchUiState(
            query = "Krk",
            content = PlaceSearchContent.Offline("Krk", WeatherError.Network(NetworkFailureKind.OFFLINE)),
            recentSearches = recents,
        )
    val error = PlaceSearchUiState(query = "Krk", content = PlaceSearchContent.Error("Krk", WeatherError.Http(503)))
    val rateLimited = PlaceSearchUiState(query = "Krk", content = PlaceSearchContent.Error("Krk", WeatherError.RateLimited()))
}
