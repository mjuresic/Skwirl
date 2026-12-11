package com.mobile.skwirl.feature.journey.planner

import android.os.Bundle
import android.os.Parcel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class JourneySavedStateTest {
    @Test
    fun restoresAnOrderedDraftIncludingUnfinishedValues() {
        val draft =
            JourneyDraft(
                origin = testOrigin.copy(region = "North", country = "Croatia"),
                stops = listOf(StopDraft(0, testStop, "45"), StopDraft(1, null, "-")),
                destination = testDestination,
                departure = testDeparture,
            )
        val encoded = JourneySavedState.encode(draft)
        @Suppress("DEPRECATION")
        assertEquals(
            emptyList<String>(),
            encoded.keySet().filterNot { encoded.get(it) is String || encoded.get(it) is Number },
        )
        assertEquals(draft, JourneySavedState.decode(parcelRoundTrip(encoded)))
    }

    @Test
    fun malformedPayloadsAreDiscardedAtomically() {
        val valid = JourneySavedState.encode(JourneyDraft(origin = testOrigin, departure = testDeparture))
        val corruptions: List<Bundle.() -> Unit> =
            listOf(
                { putString("version", "1") },
                { putInt("version", 99) },
                { putInt("stop_count", Int.MAX_VALUE) },
                { putString("origin.zone", "Not/AZone") },
                { putDouble("origin.latitude", Double.NaN) },
                { remove("origin.longitude") },
                { putInt("departure_nanos", -1) },
                { putString("departure_seconds", "bad") },
                {
                    val extreme = LocalDateTime.MAX.toInstant(ZoneOffset.UTC)
                    putString("origin.zone", "Asia/Tokyo")
                    putLong("departure_seconds", extreme.epochSecond)
                    putInt("departure_nanos", extreme.nano)
                },
            )
        corruptions.forEach { corrupt ->
            assertNull(JourneySavedState.decode(Bundle(valid).apply(corrupt)))
        }
    }

    @Test
    fun tripRecordKeepsOnlyAStartedTripsDeparture() {
        listOf(JourneySavedState.Trip(null), JourneySavedState.Trip(testDeparture)).forEach { trip ->
            assertEquals(trip, JourneySavedState.decodeTrip(parcelRoundTrip(JourneySavedState.encodeTrip(trip))))
        }
        val started = JourneySavedState.encodeTrip(JourneySavedState.Trip(testDeparture))
        assertNull(JourneySavedState.decodeTrip(Bundle(started).apply { putInt("version", 99) }))
        assertNull(JourneySavedState.decodeTrip(Bundle(started).apply { remove("departure_nanos") }))
        assertNull(JourneySavedState.decodeTrip(null))
    }
}

internal fun parcelRoundTrip(bundle: Bundle): Bundle {
    val parcel = Parcel.obtain()
    return try {
        parcel.writeBundle(bundle)
        parcel.setDataPosition(0)
        requireNotNull(parcel.readBundle())
    } finally {
        parcel.recycle()
    }
}
