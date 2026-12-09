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
import com.mobile.skwirl.core.data.diagnostics.startCitySearchTrace
import com.mobile.skwirl.core.data.diagnostics.startWeatherDashboardTrace
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.diagnostics.CitySearchTrace
import com.mobile.skwirl.feature.weather.diagnostics.DashboardLoadTrace
import com.mobile.skwirl.feature.weather.diagnostics.WeatherTraces
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Firebase Crashlytics + Performance Monitoring backend behind [SanitizingDiagnostics] (SPEC §9.1, ADR-0006).
 *
 * Compiled only when `app/google-services.json` (or `-Pskwirl.googleServicesFile`) is present at build time.
 * Only receives pre-sanitized [SanitizedNonFatalException] payloads and allow-listed attributes/trace names.
 * Collection starts disabled via `AndroidManifest.xml` metadata until the user explicitly opts in via
 * [setCollectionEnabled].
 */
internal class FirebaseDiagnosticsReporter : DiagnosticsReporter {
    private val collectionEnabled = AtomicBoolean(false)

    override fun recordException(
        throwable: SanitizedNonFatalException,
        attributes: Map<String, String>,
    ) {
        if (!collectionEnabled.get()) return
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
        if (!collectionEnabled.get()) return DisabledTraceReporter
        val trace = Firebase.performance.newTrace(name)
        trace.start()
        return FirebaseTraceReporter(trace)
    }

    override fun setCollectionEnabled(enabled: Boolean) {
        collectionEnabled.set(enabled)
        val crashlytics = Firebase.crashlytics
        crashlytics.setCrashlyticsCollectionEnabled(enabled)
        if (!enabled) {
            crashlytics.deleteUnsentReports()
        }
        Firebase.performance.isPerformanceCollectionEnabled = enabled
    }

    private object DisabledTraceReporter : DiagnosticsTraceReporter {
        override fun putAttribute(
            key: String,
            value: String,
        ) = Unit

        override fun stop() = Unit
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

internal fun createFirebaseWeatherTraces(diagnostics: Diagnostics): WeatherTraces =
    object : WeatherTraces {
        override fun startDashboardLoad(): DashboardLoadTrace {
            val trace = diagnostics.startWeatherDashboardTrace()
            return object : DashboardLoadTrace {
                override fun onSuccess(fromCache: Boolean) = trace.recordSuccess(fromCache)

                override fun onFailure(
                    error: WeatherError,
                    hadCachedForecast: Boolean,
                ) = trace.recordFailure(error, hadCachedForecast)

                override fun onCancelled() = trace.recordCancelled()

                override fun stop() = trace.stop()
            }
        }

        override fun startCitySearch(): CitySearchTrace {
            val trace = diagnostics.startCitySearchTrace()
            return object : CitySearchTrace {
                override fun onResult(
                    result: DomainResult<List<Place>, WeatherError>,
                    fromNetwork: Boolean,
                ) = trace.recordResult(result, fromNetwork)

                override fun onCancelled() = trace.recordCancelled()

                override fun stop() = trace.stop()
            }
        }
    }
