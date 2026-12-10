package com.mobile.skwirl.core.data.location

import android.icu.util.TimeZone
import android.location.Address
import android.location.Geocoder
import com.mobile.skwirl.core.domain.location.LocatedName
import com.mobile.skwirl.core.domain.location.ReverseGeocoder
import com.mobile.skwirl.core.domain.place.Coordinates
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.DateTimeException
import java.time.ZoneId
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** A name is optional, so the forecast never waits long for one. */
internal val DEFAULT_NAME_TIMEOUT: Duration = 3.seconds

/**
 * [ReverseGeocoder] on the platform [Geocoder] (Open-Meteo has no reverse geocoding). Only town-level fields are read:
 * never the street, house number or feature name. The geocoder's error text is dropped, never logged.
 */
internal class PlatformReverseGeocoder(
    private val dispatcher: CoroutineDispatcher,
    private val timeout: Duration = DEFAULT_NAME_TIMEOUT,
    private val geocoder: () -> Geocoder,
) : ReverseGeocoder {
    override suspend fun nameAt(coordinates: Coordinates): LocatedName? =
        withContext(dispatcher) {
            if (!Geocoder.isPresent()) {
                null
            } else {
                withTimeoutOrNull(timeout) { lookUp(coordinates) }?.toName()
            }
        }

    private suspend fun lookUp(coordinates: Coordinates): Address? =
        suspendCancellableCoroutine { continuation ->
            val listener =
                object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                    }

                    override fun onError(errorMessage: String?) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            try {
                geocoder().getFromLocation(coordinates.latitude, coordinates.longitude, 1, listener)
            } catch (_: IllegalArgumentException) {
                continuation.resume(null)
            }
        }

    private fun Address.toName(): LocatedName? {
        val name = listOf(locality, subAdminArea, adminArea).firstOrNull { !it.isNullOrBlank() }
        val country = countryName?.takeIf { it.isNotBlank() }
        val zones = countryCode?.takeIf { it.isNotBlank() }?.let(::zonesOf).orEmpty()
        // The country's zones matter even when no town can be named (see fallbackTimeZone).
        return if (name == null && country == null && zones.isEmpty()) {
            null
        } else {
            LocatedName(
                name = name,
                region = adminArea?.takeIf { it.isNotBlank() && it != name },
                country = country,
                countryZones = zones,
                locality = locality?.takeIf { it.isNotBlank() },
            )
        }
    }

    private fun zonesOf(countryCode: String): List<ZoneId> =
        TimeZone
            .getAvailableIDs(TimeZone.SystemTimeZoneType.CANONICAL_LOCATION, countryCode, null)
            .mapNotNull { id ->
                try {
                    ZoneId.of(id)
                } catch (_: DateTimeException) {
                    null
                }
            }
}
