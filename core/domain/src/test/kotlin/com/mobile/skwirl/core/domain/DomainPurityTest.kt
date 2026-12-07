package com.mobile.skwirl.core.domain

import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Proves :core:domain runs in qualityCheck and Kover, and guards its purity (SPEC §4, ADR-0002) at runtime: the test
 * classpath, which includes the module's whole runtime classpath, must not contain any of these frameworks.
 */
class DomainPurityTest {
    @Test
    fun domainTypesResolveWithoutFrameworkDependencies() {
        assertEquals("open-meteo", WeatherSource.OpenMeteo.id)
        assertEquals(WeatherCondition.Known.CLEAR_SKY, WeatherCondition.fromWmoCode(0))
    }

    @Test
    fun forbiddenFrameworksAreNotOnTheClasspath() {
        val loadable = FORBIDDEN_FRAMEWORK_CLASSES.filter(::isLoadable)

        assertTrue("Domain must stay pure Kotlin, but found: $loadable", loadable.isEmpty())
    }

    private fun isLoadable(className: String): Boolean =
        try {
            Class.forName(className, false, javaClass.classLoader)
            true
        } catch (_: ClassNotFoundException) {
            false
        }

    private companion object {
        val FORBIDDEN_FRAMEWORK_CLASSES =
            listOf(
                "android.os.Build",
                "androidx.compose.runtime.Composable",
                "retrofit2.Retrofit",
                "androidx.room.RoomDatabase",
                "com.mapbox.maps.MapboxMap",
                "com.google.firebase.FirebaseApp",
            )
    }
}
