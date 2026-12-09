package com.mobile.skwirl.feature.weather.settings

import android.app.LocaleManager
import android.os.LocaleList

/** Android owns the language override. An empty list follows the system languages. */
internal class AppLanguage(
    private val localeManager: LocaleManager,
) {
    var applicationLocales: LocaleList
        get() = localeManager.applicationLocales
        set(locales) {
            localeManager.applicationLocales = locales
        }

    fun clear() {
        applicationLocales = LocaleList.getEmptyLocaleList()
    }
}
