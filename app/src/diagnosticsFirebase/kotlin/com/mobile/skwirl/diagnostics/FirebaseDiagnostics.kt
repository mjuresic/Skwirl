package com.mobile.skwirl.diagnostics

import com.google.firebase.Firebase
import com.google.firebase.crashlytics.CustomKeysAndValues
import com.google.firebase.crashlytics.crashlytics
import com.google.firebase.perf.metrics.Trace
import com.google.firebase.perf.performance
import com.mobile.skwirl.core.data.diagnostics.Diagnostics
import com.mobile.skwirl.core.data.diagnostics.DiagnosticsReporter
import com.mobile.skwirl.core.data.diagnostics.DiagnosticsTraceReporter
import com.mobile.skwirl.core.data.diagnostics.SanitizedNonFatalException
import com.mobile.skwirl.core.data.diagnostics.SanitizingDiagnostics

/**
 * Firebase Crashlytics + Performance Monitoring backend behind [SanitizingDiagnostics] (SPEC §9.1, ADR-0006).
 *
 * Compiled only when `app/google-services.json` (or `-Pskwirl.googleServicesFile`) is present at build time.
 * Only receives pre-sanitized [SanitizedNonFatalException] payloads and allow-listed attributes/trace names.
 * Collection starts disabled via `AndroidManifest.xml` metadata until the user explicitly opts in via
 * [setCollectionEnabled].
 */
internal class FirebaseDiagnosticsReporter : DiagnosticsReporter {
    override fun recordException(
        throwable: SanitizedNonFatalException,
        attributes: Map<String, String>,
    ) {
        val crashlytics = Firebase.crashlytics
        if (attributes.isEmpty()) {
            crashlytics.recordException(throwable)
        } else {
            val keysAndValues =
                CustomKeysAndValues
                    .Builder()
                    .apply { attributes.forEach { (key, value) -> putString(key, value) } }
                    .build()
            crashlytics.recordException(throwable, keysAndValues)
        }
    }

    override fun startTrace(name: String): DiagnosticsTraceReporter {
        val trace = Firebase.performance.newTrace(name)
        trace.start()
        return FirebaseTraceReporter(trace)
    }

    override fun setCollectionEnabled(enabled: Boolean) {
        val crashlytics = Firebase.crashlytics
        crashlytics.setCrashlyticsCollectionEnabled(enabled)
        if (!enabled) {
            crashlytics.deleteUnsentReports()
        }
        Firebase.performance.isPerformanceCollectionEnabled = enabled
    }

    private class FirebaseTraceReporter(
        private val trace: Trace,
    ) : DiagnosticsTraceReporter {
        override fun putAttribute(
            key: String,
            value: String,
        ) {
            trace.putAttribute(key, value)
        }

        override fun stop() {
            trace.stop()
        }
    }
}

internal fun createFirebaseDiagnostics(): Diagnostics = SanitizingDiagnostics(FirebaseDiagnosticsReporter())
