package com.mobile.skwirl.core.domain.place

import com.mobile.skwirl.core.domain.result.DomainResult

/**
 * Validation errors returned by [Coordinates.create].
 */
sealed interface CoordinatesError {
    data class InvalidLatitude(
        val value: Double,
    ) : CoordinatesError

    data class InvalidLongitude(
        val value: Double,
    ) : CoordinatesError
}

/**
 * Validated WGS84 geographic coordinates in decimal degrees.
 *
 * Invariants:
 * - [latitude] is finite and in `[-90.0, 90.0]`.
 * - [longitude] is finite and in `[-180.0, 180.0]`.
 * - `-0.0` is normalised to `+0.0` so value equality matches numeric equality.
 *
 * Prefer [create] at untrusted boundaries (API, user input) so invalid inputs are handled as typed errors rather than
 * exceptions. Use [of] only for trusted constants or test fixtures; it throws [IllegalArgumentException] on invalid
 * input.
 */
class Coordinates private constructor(
    val latitude: Double,
    val longitude: Double,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Coordinates) return false
        return latitude == other.latitude && longitude == other.longitude
    }

    override fun hashCode(): Int {
        var result = latitude.hashCode()
        result = HASH_MULTIPLIER * result + longitude.hashCode()
        return result
    }

    override fun toString(): String = "Coordinates(latitude=$latitude, longitude=$longitude)"

    companion object {
        const val MIN_LATITUDE: Double = -90.0
        const val MAX_LATITUDE: Double = 90.0
        const val MIN_LONGITUDE: Double = -180.0
        const val MAX_LONGITUDE: Double = 180.0
        private const val HASH_MULTIPLIER: Int = 31

        /**
         * Validates [latitude] (checked first) and [longitude], returning [DomainResult.Success] with normalised
         * coordinates or [DomainResult.Failure] with the offending axis. Never throws.
         */
        fun create(
            latitude: Double,
            longitude: Double,
        ): DomainResult<Coordinates, CoordinatesError> =
            when {
                !latitude.isFinite() || latitude !in MIN_LATITUDE..MAX_LATITUDE -> {
                    DomainResult.Failure(CoordinatesError.InvalidLatitude(latitude))
                }

                !longitude.isFinite() || longitude !in MIN_LONGITUDE..MAX_LONGITUDE -> {
                    DomainResult.Failure(CoordinatesError.InvalidLongitude(longitude))
                }

                else -> {
                    DomainResult.Success(
                        Coordinates(
                            latitude = normalizeZero(latitude),
                            longitude = normalizeZero(longitude),
                        ),
                    )
                }
            }

        /**
         * Creates validated [Coordinates] or throws [IllegalArgumentException] when [latitude] or [longitude] is out
         * of bounds or non-finite. Intended for trusted literals and deterministic test fixtures.
         */
        fun of(
            latitude: Double,
            longitude: Double,
        ): Coordinates =
            when (val result = create(latitude, longitude)) {
                is DomainResult.Success -> {
                    result.value
                }

                is DomainResult.Failure -> {
                    val message =
                        when (val error = result.error) {
                            is CoordinatesError.InvalidLatitude -> {
                                "Latitude must be finite and in $MIN_LATITUDE..$MAX_LATITUDE, was ${error.value}"
                            }

                            is CoordinatesError.InvalidLongitude -> {
                                "Longitude must be finite and in $MIN_LONGITUDE..$MAX_LONGITUDE, was ${error.value}"
                            }
                        }
                    throw IllegalArgumentException(message)
                }
            }

        private fun normalizeZero(value: Double): Double = if (value == 0.0) 0.0 else value
    }
}
