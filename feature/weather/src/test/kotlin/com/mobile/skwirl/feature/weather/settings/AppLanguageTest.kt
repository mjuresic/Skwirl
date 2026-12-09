package com.mobile.skwirl.feature.weather.settings

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.test.core.app.ApplicationProvider
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.ConfigurationLocaleProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class AppLanguageTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun appLanguageReadsWritesAndClearsThePlatformOverride() {
        val manager = context.getSystemService(LocaleManager::class.java)
        val original = manager.applicationLocales
        val language = AppLanguage(manager)
        try {
            for (tag in listOf("hr", "en")) {
                val locales = LocaleList.forLanguageTags(tag)
                language.applicationLocales = locales
                assertEquals(locales, manager.applicationLocales)
                assertEquals(locales, AppLanguage(manager).applicationLocales)
            }
            language.clear()
            assertEquals(LocaleList.getEmptyLocaleList(), manager.applicationLocales)
        } finally {
            manager.applicationLocales = original
        }
    }

    @Test
    fun formattingUsesTheSupportedLocaleFromTheAppConfiguration() {
        val expected =
            mapOf(
                "hr-HR,en-US" to Locale.forLanguageTag("hr-HR"),
                "fr-FR,hr-HR" to Locale.forLanguageTag("hr-HR"),
                "en-GB,hr-HR" to Locale.UK,
                "fr-FR" to Locale.ENGLISH,
            )
        for ((tags, locale) in expected) {
            val configuration = Configuration(context.resources.configuration)
            configuration.setLocales(LocaleList.forLanguageTags(tags))
            val configuredContext = context.createConfigurationContext(configuration)
            assertEquals(locale, ConfigurationLocaleProvider(configuredContext).locale())
        }
    }

    @Test
    @Config(qualifiers = "hr-rHR")
    fun croatianResourcesSelectOneFewAndOtherForms() {
        val resources = context.resources
        val expected =
            mapOf(
                1 to "1 Celzijev stupanj",
                2 to "2 Celzijeva stupnja",
                3 to "3 Celzijeva stupnja",
                4 to "4 Celzijeva stupnja",
                5 to "5 Celzijevih stupnjeva",
                11 to "11 Celzijevih stupnjeva",
                21 to "21 Celzijev stupanj",
                22 to "22 Celzijeva stupnja",
            )
        for ((count, text) in expected) {
            assertEquals(text, resources.getQuantityString(R.plurals.weather_spoken_degrees_celsius, count, count))
        }
    }
}
