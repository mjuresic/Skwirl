package com.mobile.skwirl.feature.journey

import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

@Composable
internal fun journeyLocale(): Locale = supportedJourneyLocale(LocalConfiguration.current.locales)

internal fun supportedJourneyLocale(locales: LocaleList): Locale {
    for (index in 0 until locales.size()) {
        val locale = locales[index] ?: continue
        if (locale.language == "en" || locale.language == "hr") return locale
    }
    return Locale.ENGLISH
}
