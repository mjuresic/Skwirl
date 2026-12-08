package com.mobile.skwirl.diagnostics

import com.google.firebase.Firebase
import com.google.firebase.crashlytics.CustomKeysAndValues
import com.google.firebase.crashlytics.crashlytics
import com.google.firebase.perf.metrics.Trace
import com.google.firebase.perf.performance
import com.mobile.skwirl.core.data.diagnostics.Diagnostics
import com.mobile.skwirl.core.data.diagnostics.DiagnosticsTrace
import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Firebase Crashlytics + Performance Monitoring implementation of [Diagnostics] (SPEC §9.1, ADR-0006).
 *
 * Compiled only when `app/google-services.json` (or `-Pskwirl.googleServicesFile`) is present at build time.
 * Collection starts disabled via `AndroidManifest.xml` metadata until the user explicitly opts in via
 * [setCollectionEnabled].
 */
internal class FirebaseDiagnostics : Diagnostics {
    override val isConfigured: Boolean = true

    override fun recordNonFatal(
        throwable: Throwable,
        attributes: Map<String, String>,
    ) {
        if (throwable is CancellationException) return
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

    override fun startTrace(name: String): DiagnosticsTrace {
        val trace = Firebase.performance.newTrace(name)
        trace.start()
        return FirebaseDiagnosticsTrace(trace)
    }

    override fun setCollectionEnabled(enabled: Boolean) {
        val crashlytics = Firebase.crashlytics
        crashlytics.setCrashlyticsCollectionEnabled(enabled)
        if (!enabled) {
            crashlytics.deleteUnsentReports()
        }
        Firebase.performance.isPerformanceCollectionEnabled = enabled
    }

    private class FirebaseDiagnosticsTrace(
        private val trace: Trace,
    ) : DiagnosticsTrace {
        private val stopped = AtomicBoolean(false)

        override fun putAttribute(
            key: String,
            value: String,
        ) {
            if (!stopped.get()) {
                trace.putAttribute(key, value)
            }
        }

        override fun stop() {
            if (stopped.compareAndSet(false, true)) {
                trace.stop()
            }
        }
    }
}
