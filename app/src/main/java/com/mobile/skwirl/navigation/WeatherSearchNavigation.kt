package com.mobile.skwirl.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember

/** Search closes only after the selection has been stored by the search state holder. */
@Stable
class WeatherSearchNavigation internal constructor(
    private val navigation: SkwirlNavigationState,
) {
    fun openSearch() = navigation.navigate(PlaceSearchKey)

    fun closeSearch() = navigation.close(PlaceSearchKey)
}

@Composable
fun rememberWeatherSearchNavigation(navigation: SkwirlNavigationState): WeatherSearchNavigation =
    remember(navigation) { WeatherSearchNavigation(navigation) }
