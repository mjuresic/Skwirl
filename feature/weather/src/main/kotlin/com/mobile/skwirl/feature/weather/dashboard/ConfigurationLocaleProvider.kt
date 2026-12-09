package com.mobile.skwirl.feature.weather.dashboard

import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Locale

/** Keeps retained forecast presenters in sync with Android's per-app resource configuration. */
internal class ConfigurationLocaleProvider(
    private val context: Context,
) : LocaleProvider {
    override fun locale(): Locale {
        val locales = context.resources.configuration.locales
        for (index in 0 until locales.size()) {
            val locale = locales[index] ?: continue
            if (locale.language in SupportedLanguages) return locale
        }
        return Locale.ENGLISH
    }

    override val changes: Flow<Locale> =
        callbackFlow {
            val callback =
                object : ComponentCallbacks {
                    override fun onConfigurationChanged(newConfig: Configuration) {
                        trySend(locale())
                    }

                    @Suppress("OVERRIDE_DEPRECATION")
                    override fun onLowMemory() = Unit
                }
            context.registerComponentCallbacks(callback)
            trySend(locale())
            awaitClose { context.unregisterComponentCallbacks(callback) }
        }.distinctUntilChanged()

    private companion object {
        val SupportedLanguages = setOf("en", "hr")
    }
}
