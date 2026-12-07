package com.mobile.skwirl.core.data.weather.openmeteo

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import java.time.Instant
import java.time.ZoneId

internal val zagreb =
    Place(
        name = "Zagreb",
        timeZone = ZoneId.of("Europe/Zagreb"),
        coordinates = Coordinates.of(latitude = 45.815, longitude = 15.982),
    )

internal val split =
    Place(
        name = "Split",
        timeZone = ZoneId.of("Europe/Zagreb"),
        coordinates = Coordinates.of(latitude = 43.508, longitude = 16.440),
    )

internal val retrievedAt: Instant = Instant.parse("2026-12-07T20:38:18Z")

internal fun fixture(name: String): String =
    checkNotNull(object {}.javaClass.getResource("/openmeteo/$name")) { "Missing fixture $name" }.readText()
