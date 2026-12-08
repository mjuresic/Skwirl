package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import java.time.ZoneId

/**
 * Stand-in until places can be searched and saved (W-011, W-012): Zagreb, with public city-centre coordinates. It is not
 * derived from the device or the user.
 */
class DemoPlaceProvider : DefaultPlaceProvider {
    override suspend fun defaultPlace(): Place = Zagreb

    private companion object {
        val Zagreb =
            Place(
                name = "Zagreb",
                timeZone = ZoneId.of("Europe/Zagreb"),
                coordinates = Coordinates.of(latitude = 45.815, longitude = 15.982),
                country = "Croatia",
            )
    }
}
