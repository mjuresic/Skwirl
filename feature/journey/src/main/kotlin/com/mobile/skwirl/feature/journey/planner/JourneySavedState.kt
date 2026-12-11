package com.mobile.skwirl.feature.journey.planner

import android.os.BadParcelableException
import android.os.Bundle
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Versioned, flat saved-state payloads: the input fields, and whether a trip was planned or started from them. An invalid
 * payload falls back to an empty form or an unplanned one. Both live here so the format is in one place.
 */
@Suppress("TooManyFunctions")
internal object JourneySavedState {
    const val KEY = "journey.inputs"
    const val TRIP_KEY = "journey.trip"
    private const val VERSION = 1
    private const val NANOS_PER_SECOND = 1_000_000_000
    private const val MAX_PLACE_TEXT = 512

    // Keep the draft representable even if the user later changes the origin time zone.
    private val earliestDeparture = LocalDateTime.MIN.toInstant(ZoneOffset.MIN)
    private val latestDeparture = LocalDateTime.MAX.toInstant(ZoneOffset.MAX)

    fun encode(draft: JourneyDraft): Bundle =
        Bundle().apply {
            putInt("version", VERSION)
            putPlace("origin", draft.origin)
            putPlace("destination", draft.destination)
            draft.departure?.let {
                putLong("departure_seconds", it.epochSecond)
                putInt("departure_nanos", it.nano)
            }
            putInt("stop_count", draft.stops.size)
            draft.stops.forEachIndexed { index, stop ->
                putPlace("stop_$index", stop.place)
                putString("stop_$index.minutes", stop.minutes)
            }
        }

    /**
     * The planned trip on screen. A trip that was not started is planned again from its form, so "leave now" means the
     * time of the restore; a started one keeps the departure it is being driven with.
     */
    data class Trip(
        val startedDeparture: Instant?,
    )

    fun encodeTrip(trip: Trip): Bundle =
        Bundle().apply {
            putInt("version", VERSION)
            trip.startedDeparture?.let {
                putLong("departure_seconds", it.epochSecond)
                putInt("departure_nanos", it.nano)
            }
        }

    fun decodeTrip(bundle: Bundle?): Trip? =
        try {
            bundle?.run {
                checkPayload(required<Int>("version") == VERSION)
                Trip(readDeparture())
            }
        } catch (_: InvalidPayload) {
            null
        } catch (_: BadParcelableException) {
            null
        }

    fun decode(bundle: Bundle?): JourneyDraft? =
        try {
            bundle?.readDraft()
        } catch (_: DateTimeException) {
            null
        } catch (_: InvalidPayload) {
            null
        } catch (_: BadParcelableException) {
            null
        }

    private fun Bundle.readDraft(): JourneyDraft {
        checkPayload(required<Int>("version") == VERSION)
        val count = required<Int>("stop_count")
        checkPayload(count in 0..MAX_STOPS)
        return JourneyDraft(
            origin = readPlace("origin"),
            stops =
                List(count) { index ->
                    val minutes = required<String>("stop_$index.minutes")
                    checkPayload(minutes.length <= MAX_DURATION_LENGTH)
                    StopDraft(index, readPlace("stop_$index"), minutes)
                },
            destination = readPlace("destination"),
            departure = readDeparture(),
        )
    }

    private fun Bundle.readDeparture(): Instant? {
        if (!containsKey("departure_seconds") && !containsKey("departure_nanos")) return null
        val seconds = required<Long>("departure_seconds")
        val nanos = required<Int>("departure_nanos")
        if (nanos !in 0 until NANOS_PER_SECOND) throw InvalidPayload()
        val instant = Instant.ofEpochSecond(seconds, nanos.toLong())
        checkPayload(instant in earliestDeparture..latestDeparture)
        return instant
    }

    private fun Bundle.putPlace(
        prefix: String,
        place: Place?,
    ) {
        // Explicit presence lets the decoder distinguish an empty field from a damaged selected place.
        putInt("$prefix.present", if (place == null) 0 else 1)
        if (place != null) {
            putString("$prefix.name", place.name.take(MAX_PLACE_TEXT))
            putString("$prefix.zone", place.timeZone.id)
            putDouble("$prefix.latitude", place.coordinates.latitude)
            putDouble("$prefix.longitude", place.coordinates.longitude)
            place.region?.let { putString("$prefix.region", it.take(MAX_PLACE_TEXT)) }
            place.country?.let { putString("$prefix.country", it.take(MAX_PLACE_TEXT)) }
        }
    }

    private fun Bundle.readPlace(prefix: String): Place? {
        val present = required<Int>("$prefix.present")
        if (present == 0) return null
        checkPayload(present == 1)
        val name = readText("$prefix.name")?.takeUnless(String::isBlank) ?: throw InvalidPayload()
        val coordinates = Coordinates.create(required("$prefix.latitude"), required("$prefix.longitude"))
        if (coordinates !is DomainResult.Success) throw InvalidPayload()
        return Place(
            name = name,
            timeZone = ZoneId.of(required("$prefix.zone")),
            coordinates = coordinates.value,
            region = readText("$prefix.region"),
            country = readText("$prefix.country"),
        )
    }

    private fun Bundle.readText(key: String): String? =
        if (containsKey(key)) required<String>(key).also { if (it.length > MAX_PLACE_TEXT) throw InvalidPayload() } else null

    // Typed Bundle getters substitute defaults on a type mismatch; inspect the raw primitive instead.
    @Suppress("DEPRECATION")
    private inline fun <reified T> Bundle.required(key: String): T = get(key) as? T ?: throw InvalidPayload()

    private fun checkPayload(condition: Boolean) {
        if (!condition) throw InvalidPayload()
    }

    private class InvalidPayload : Exception()
}
