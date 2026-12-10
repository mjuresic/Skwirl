package com.mobile.skwirl.core.domain.location

import com.mobile.skwirl.core.domain.place.Coordinates
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Duration
import java.time.Instant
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
 * @property name the town, never a street address; `null` when only the country is known.
 * @property countryZones the time zones of the country, when known; see [fallbackTimeZone].
 * @property locality the city, town or village itself; `null` when [name] is only a district or a region.
 */
data class LocatedName(
    val name: String?,
    val region: String?,
    val country: String?,
    val countryZones: List<ZoneId> = emptyList(),
    val locality: String? = null,
)

/**
 * The time zone at a position, which decides the local hours and days of its forecast (ADR-0008). `null` when it cannot
 * be told (offline, provider failure). Implementations are main-safe, time-bounded and propagate cancellation.
 */
fun interface TimeZoneLookup {
    suspend fun zoneAt(coordinates: Coordinates): ZoneId?
}

private const val SAME_CLOCK_DAYS = 366L

/** How far ahead two zones must show the same clock to be interchangeable: well past any forecast. */
private val SAME_CLOCK_SPAN = Duration.ofDays(SAME_CLOCK_DAYS)

/**
 * The zone to use when [TimeZoneLookup] cannot answer, from what the country's [countryZones] allow:
 * - country unknown: the [deviceZone], right almost always and nothing contradicts it;
 * - the device zone is one of the country's (or an alias with the same rules): the device zone;
 * - otherwise, if every zone of the country shows the same clock for the year from [at] (one civil time under several
 *   ids, e.g. Germany): that zone;
 * - otherwise `null`: the device's clock is from elsewhere and the country alone does not say which zone applies, so
 *   no hours or days can be shown truthfully.
 */
fun fallbackTimeZone(
    deviceZone: ZoneId,
    countryZones: List<ZoneId>,
    at: Instant,
): ZoneId? =
    when {
        countryZones.isEmpty() -> deviceZone
        countryZones.any { it == deviceZone || it.rules == deviceZone.rules } -> deviceZone
        else -> countryZones.first().takeIf { first -> countryZones.all { it.clockFrom(at) == first.clockFrom(at) } }
    }

/** The offset at [at] and every change of it within [SAME_CLOCK_SPAN]. */
private fun ZoneId.clockFrom(at: Instant): List<Any> {
    val end = at.plus(SAME_CLOCK_SPAN)
    val changes =
        generateSequence(rules.nextTransition(at)) { rules.nextTransition(it.instant) }
            .takeWhile { it.instant.isBefore(end) }
            .map { it.instant to it.offsetAfter }
    return listOf(rules.getOffset(at)) + changes.toList()
}
