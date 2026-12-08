package com.mobile.skwirl.diagnostics

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.mobile.skwirl.BuildConfig
import com.mobile.skwirl.core.data.diagnostics.NoOpDiagnostics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Verifies the credential-free no-op wiring and manifest consent defaults (SPEC §9.1, ADR-0006). */
@RunWith(RobolectricTestRunner::class)
class DiagnosticsSelectionTest {
    @Test
    fun selectsNoOpDiagnosticsWhenFirebaseIsNotConfigured() {
        val diagnostics = DiagnosticsModule.provideDiagnostics()

        assertEquals(BuildConfig.FIREBASE_CONFIGURED, diagnostics.isConfigured)
        if (!BuildConfig.FIREBASE_CONFIGURED) {
            assertSame(NoOpDiagnostics, diagnostics)
            assertThrows(ClassNotFoundException::class.java) {
                Class.forName("com.google.firebase.Firebase")
            }
            assertThrows(ClassNotFoundException::class.java) {
                Class.forName("com.google.firebase.analytics.FirebaseAnalytics")
            }
        }
    }

    @Test
    fun manifestDisablesCrashlyticsAndPerformanceCollectionByDefault() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appInfo =
            context.packageManager.getApplicationInfo(
                context.packageName,
                PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
            )
        val metaData = requireNotNull(appInfo.metaData) { "Expected application meta-data bundle" }

        assertFalse(metaData.getBoolean("firebase_crashlytics_collection_enabled", true))
        assertFalse(metaData.getBoolean("firebase_performance_collection_enabled", true))
        // Must remain unset/false so Settings (W-018) can enable Performance Monitoring at runtime on opt-in.
        assertFalse(metaData.getBoolean("firebase_performance_collection_deactivated", false))
    }
}
