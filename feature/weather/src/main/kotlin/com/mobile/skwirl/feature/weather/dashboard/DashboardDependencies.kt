package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.place.Place
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.util.Locale
import javax.inject.Qualifier

/**
 * The place the dashboard opens on when none was selected. `null` shows the welcome state. W-012 replaces the demo
 * binding with the last chosen place; suspending so that it can come from disk. Called on the main thread, so an
 * implementation must be main-safe.
 */
fun interface DefaultPlaceProvider {
    val selections: Flow<Place?>? get() = null

    suspend fun defaultPlace(): Place?
}

/** The locale to format with, read each time so that a language change is picked up. */
fun interface LocaleProvider {
    val changes: Flow<Locale> get() = flowOf(locale())

    fun locale(): Locale
}

/**
 * Dispatcher for building presentation models off the main thread. The feature's own qualifier: the shared
 * `@DefaultDispatcher` lives in `:core:data`, which features must not depend on (ADR-0002).
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class PresentationDispatcher
