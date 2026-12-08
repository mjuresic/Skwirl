package com.mobile.skwirl.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.feature.weather.search.ui.PlaceSelectionHandoff
import com.mobile.skwirl.feature.weather.search.ui.rememberPlaceSelectionHandoff

/**
 * How Weather and city search reach each other (ADR-0010 "Adding a screen"): search is pushed on the Weather stack, and
 * a chosen place is handed to the Weather home before search closes, so the dashboard shows exactly that place. Closing
 * without a choice leaves the Weather home's place as it was.
 */
@Stable
class WeatherSearchNavigation internal constructor(
    private val navigation: SkwirlNavigationState,
    val placeSelections: PlaceSelectionHandoff,
) {
    fun openSearch() = navigation.navigate(PlaceSearchKey)

    fun choose(place: Place) {
        placeSelections.deliver(place)
        navigation.close(PlaceSearchKey)
    }

    fun closeSearch() = navigation.close(PlaceSearchKey)
}

@Composable
fun rememberWeatherSearchNavigation(navigation: SkwirlNavigationState): WeatherSearchNavigation {
    val handoff = rememberPlaceSelectionHandoff()
    return remember(navigation, handoff) { WeatherSearchNavigation(navigation, handoff) }
}
