package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import javax.inject.Qualifier

/**
 * The place the dashboard opens on when none was selected. `null` shows the welcome state. W-012 replaces the demo
 * binding with the last chosen place; suspending so that it can come from disk. Called on the main thread, so an
 * implementation must be main-safe.
 */
fun interface DefaultPlaceProvider {
    suspend fun defaultPlace(): Place?
}

/**
 * Stand-in until places can be searched and saved (W-011, W-012): Zagreb, with public city-centre coordinates. It is not
 * derived from the device or the user.
 */
class DemoPlaceProvider
    @Inject
    constructor() : DefaultPlaceProvider {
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

/** The locale to format with, read each time so that a language change is picked up. */
fun interface LocaleProvider {
    fun locale(): Locale
}

/**
 * Dispatcher for building presentation models off the main thread. The feature's own qualifier: the shared
 * `@DefaultDispatcher` lives in `:core:data`, which features must not depend on (ADR-0002).
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class PresentationDispatcher
