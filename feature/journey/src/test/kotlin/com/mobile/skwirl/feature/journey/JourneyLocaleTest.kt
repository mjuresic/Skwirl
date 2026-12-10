package com.mobile.skwirl.feature.journey

import android.os.LocaleList
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class JourneyLocaleTest {
    @Test
    fun selectsTheFirstSupportedAppLocaleOrEnglish() {
        assertEquals(Locale.ENGLISH, supportedJourneyLocale(LocaleList.forLanguageTags("fr-FR")))
        assertEquals(
            Locale.forLanguageTag("hr-HR"),
            supportedJourneyLocale(LocaleList.forLanguageTags("fr-FR,hr-HR,en-GB")),
        )
        assertEquals(Locale.UK, supportedJourneyLocale(LocaleList.forLanguageTags("en-GB,hr-HR")))
    }
}
