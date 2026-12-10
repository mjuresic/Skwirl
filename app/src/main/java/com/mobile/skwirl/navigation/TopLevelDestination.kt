package com.mobile.skwirl.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import com.mobile.skwirl.R

/**
 * The top-level destinations, in navigation order (docs/design/SCREENS.md §0). The first one is the start destination.
 * Selection swaps an outlined icon for a filled one, so it does not depend on colour (TOKENS.md §1).
 */
enum class TopLevelDestination(
    val rootKey: NavKey,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val selectedIcon: Int,
) {
    WEATHER(WeatherKey, R.string.nav_weather, R.drawable.ic_nav_weather, R.drawable.ic_nav_weather_selected),
    JOURNEY(JourneyKey, R.string.nav_journey, R.drawable.ic_nav_journey, R.drawable.ic_nav_journey_selected),
}

/** The destinations this build offers. Journey is on by default and can be built out with `-Pskwirl.journey=false`. */
fun enabledDestinations(journeyEnabled: Boolean): List<TopLevelDestination> =
    TopLevelDestination.entries.filter { it != TopLevelDestination.JOURNEY || journeyEnabled }
