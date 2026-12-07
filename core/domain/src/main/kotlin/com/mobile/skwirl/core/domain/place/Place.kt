package com.mobile.skwirl.core.domain.place

import java.time.ZoneId

/**
 * A named geographic location with enough administrative context to disambiguate same-name places and an explicit
 * [timeZone] used for all local calendar days and display formatting (ADR-0008).
 */
data class Place(
    val name: String,
    val timeZone: ZoneId,
    val coordinates: Coordinates,
    val region: String? = null,
    val country: String? = null,
) {
    init {
        require(name.isNotBlank()) { "Place name must not be blank" }
    }
}
