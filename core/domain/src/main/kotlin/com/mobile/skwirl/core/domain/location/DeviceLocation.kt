package com.mobile.skwirl.core.domain.location

import com.mobile.skwirl.core.domain.place.Coordinates
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.ZoneId

/** Decimal places kept of a device position: 0.01°, about 1.1 km north to south. */
private const val DEVICE_COORDINATE_SCALE = 2

/**
 * A device position as the app is allowed to keep and send it: ample for a weather forecast (the models are no finer),
 * too coarse to name a home or an address (SPEC §9).
 */
fun Coordinates.coarsened(): Coordinates = Coordinates.of(latitude.rounded(), longitude.rounded())

private fun Double.rounded(): Double = BigDecimal.valueOf(this).setScale(DEVICE_COORDINATE_SCALE, RoundingMode.HALF_UP).toDouble()

/**
 * Names the town around a position. A name is a convenience: every failure is `null`, and the forecast is still shown.
 * Implementations are main-safe, time-bounded and propagate cancellation.
 */
fun interface ReverseGeocoder {
    suspend fun nameAt(coordinates: Coordinates): LocatedName?
}

/**
 * @property name the town, never a street address.
 * @property countryZones the time zones of the country, when known; see [timeZoneAt].
 */
data class LocatedName(
    val name: String,
    val region: String?,
    val country: String?,
    val countryZones: List<ZoneId> = emptyList(),
)

/**
 * The time zone to show a device position's forecast in. The device's own zone is right almost always; when it does not
 * belong to the country the position is in (a manually set clock, an emulator) and that country has exactly one zone,
 * that zone is used, so hours and days are the place's own (ADR-0008).
 */
fun timeZoneAt(
    deviceZone: ZoneId,
    countryZones: List<ZoneId>,
): ZoneId = if (deviceZone in countryZones) deviceZone else countryZones.singleOrNull() ?: deviceZone
