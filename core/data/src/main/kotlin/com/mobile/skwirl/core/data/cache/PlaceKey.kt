package com.mobile.skwirl.core.data.cache

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.ZoneId

/**
 * Canonical cache key derived from consistently rounded WGS84 coordinates (4 decimal places, ~11 m at the equator,
 * `HALF_UP`, `-0.0000` normalised to `0.0000`) and the location's [ZoneId] identifier.
 *
 * Including [ZoneId] guarantees that daily local-date boundaries produced for a cached forecast match the queried
 * place's time zone (ADR-0008, ADR-0009, ADR-0011). Never log this key because it contains coordinates.
 */
@JvmInline
value class PlaceKey(
    val value: String,
) {
    init {
        require(value.isNotBlank()) { "PlaceKey must not be blank" }
    }

    companion object {
        const val COORDINATE_SCALE: Int = 4
        private val ZERO_SCALED: BigDecimal = BigDecimal.ZERO.setScale(COORDINATE_SCALE)

        fun from(place: Place): PlaceKey = from(place.coordinates, place.timeZone)

        fun from(
            coordinates: Coordinates,
            timeZone: ZoneId,
        ): PlaceKey {
            val lat = roundCoordinate(coordinates.latitude)
            val lon = roundCoordinate(coordinates.longitude)
            return PlaceKey("$lat,$lon|${timeZone.id}")
        }

        private fun roundCoordinate(degrees: Double): String {
            val scaled = BigDecimal.valueOf(degrees).setScale(COORDINATE_SCALE, RoundingMode.HALF_UP)
            val normalized = if (scaled.compareTo(BigDecimal.ZERO) == 0) ZERO_SCALED else scaled
            return normalized.toPlainString()
        }
    }
}
