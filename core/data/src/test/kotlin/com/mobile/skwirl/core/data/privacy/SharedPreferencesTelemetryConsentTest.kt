package com.mobile.skwirl.core.data.privacy

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.mobile.skwirl.core.data.diagnostics.Diagnostics
import com.mobile.skwirl.core.data.diagnostics.DiagnosticsReporter
import com.mobile.skwirl.core.data.diagnostics.DiagnosticsTraceReporter
import com.mobile.skwirl.core.data.diagnostics.NoOpDiagnostics
import com.mobile.skwirl.core.data.diagnostics.SanitizedNonFatalException
import com.mobile.skwirl.core.data.diagnostics.SanitizingDiagnostics
import com.mobile.skwirl.core.domain.privacy.TelemetryConsentWriteFailure
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The stored choice and the code path to the telemetry SDKs: [SanitizingDiagnostics] is what a Firebase build binds,
 * with the reporter standing in for `FirebaseDiagnosticsReporter`.
 */
@RunWith(RobolectricTestRunner::class)
class SharedPreferencesTelemetryConsentTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val preferences = context.getSharedPreferences(PRIVACY_PREFERENCES, Context.MODE_PRIVATE)
    private val reporter = RecordingReporter()

    private fun TestScope.consent(
        stored: SharedPreferences = preferences,
        diagnostics: Diagnostics = SanitizingDiagnostics(reporter),
    ) = SharedPreferencesTelemetryConsent({ stored }, diagnostics, StandardTestDispatcher(testScheduler))

    @Test
    fun `collection is off until chosen and applying at start keeps it off`() =
        runTest {
            val consent = consent()

            assertFalse(consent.enabled.first())
            consent.applyStored()

            assertEquals(listOf(false), reporter.collection)
            assertTrue(consent.isAvailable)
        }

    @Test
    fun `choosing drives collection at once and survives a restart`() =
        runTest {
            val consent = consent()
            consent.enabled.test {
                assertFalse(awaitItem())
                consent.setEnabled(true)
                assertTrue(awaitItem())
                consent.setEnabled(false)
                assertFalse(awaitItem())
                consent.setEnabled(true)
                assertTrue(awaitItem())
            }
            assertEquals(listOf(true, false, true), reporter.collection)

            val restarted = consent()
            restarted.applyStored()

            assertTrue(restarted.enabled.first())
            assertEquals(listOf(true, false, true, true), reporter.collection)
        }

    @Test
    fun `an opt-in that cannot be stored enables nothing`() =
        runTest {
            val consent = consent(stored = Unwritable(preferences))

            val failure = runCatching { consent.setEnabled(true) }.exceptionOrNull()

            assertTrue(failure is TelemetryConsentWriteFailure)
            assertEquals(emptyList<Boolean>(), reporter.collection)
            assertFalse(consent.enabled.first())
        }

    @Test
    fun `an opt-out applies even when it cannot be stored`() =
        runTest {
            preferences.edit().putBoolean(TELEMETRY_ENABLED_KEY, true).commit()
            val consent = consent(stored = Unwritable(preferences))

            val failure = runCatching { consent.setEnabled(false) }.exceptionOrNull()

            assertTrue(failure is TelemetryConsentWriteFailure)
            assertEquals(listOf(false), reporter.collection)
            assertFalse(consent.enabled.first())
        }

    @Test
    fun `a build without a backend has nothing to offer`() =
        runTest {
            assertFalse(consent(diagnostics = NoOpDiagnostics).isAvailable)
        }

    private class RecordingReporter : DiagnosticsReporter {
        val collection = mutableListOf<Boolean>()

        override fun recordException(
            throwable: SanitizedNonFatalException,
            attributes: Map<String, String>,
        ) = Unit

        override fun startTrace(name: String): DiagnosticsTraceReporter = error("No trace expected")

        override fun setCollectionEnabled(enabled: Boolean) {
            collection += enabled
        }
    }

    /** Preferences whose writes never reach the disk. */
    private class Unwritable(
        private val delegate: SharedPreferences,
    ) : SharedPreferences by delegate {
        override fun edit(): SharedPreferences.Editor {
            val editor = delegate.edit()
            return object : SharedPreferences.Editor by editor {
                override fun putBoolean(
                    key: String?,
                    value: Boolean,
                ): SharedPreferences.Editor {
                    editor.putBoolean(key, value)
                    return this
                }

                override fun commit(): Boolean {
                    editor.apply()
                    return false
                }
            }
        }
    }
}
