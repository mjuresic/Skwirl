package com.mobile.skwirl.core.data.diagnostics

import kotlinx.coroutines.CancellationException

/**
 * Low-level backend seam behind [SanitizingDiagnostics].
 *
 * Implementations (such as `FirebaseDiagnosticsReporter` in `:app`) only receive already-sanitized throwables,
 * approved trace names and allow-listed low-cardinality attributes, and can be replaced with a recording fake
 * in JVM unit tests.
 */
interface DiagnosticsReporter {
    fun recordException(
        throwable: SanitizedNonFatalException,
        attributes: Map<String, String>,
    )

    fun startTrace(name: String): DiagnosticsTraceReporter

    fun setCollectionEnabled(enabled: Boolean)
}

/** Low-level active trace handle behind [SanitizingDiagnostics]. */
interface DiagnosticsTraceReporter {
    fun putAttribute(
        key: String,
        value: String,
    )

    fun stop()
}

/**
 * Privacy-enforcing [Diagnostics] adapter that sanitizes every throwable, filters every attribute against
 * [DiagnosticsSanitizer], and suppresses telemetry collection while user consent is disabled (`TelemetryConsent`,
 * SPEC §9.1, ADR-0006).
 */
class SanitizingDiagnostics(
    private val reporter: DiagnosticsReporter,
    initialCollectionEnabled: Boolean = false,
) : Diagnostics {
    // Keep consent changes and reporter calls under the same lock so revocation cannot race a trace write or stop.
    private val consentLock = Any()
    private var collectionEnabled = initialCollectionEnabled
    private var consentGeneration = 0L

    override val isConfigured: Boolean = true

    override fun recordNonFatal(
        throwable: Throwable,
        category: DiagnosticsErrorCategory,
        attributes: Set<DiagnosticsAttribute>,
    ) {
        val raw = linkedMapOf<String, String>()
        attributes.forEach { attribute ->
            raw[attribute.key.wireKey] = attribute.wireValue
        }
        // The explicit category always wins over a conflicting Category attribute.
        raw[DiagnosticsAttributeKey.CATEGORY.wireKey] = category.wireValue
        recordNonFatalInternal(throwable, category, raw)
    }

    override fun startTrace(name: DiagnosticsTraceName): DiagnosticsTrace =
        synchronized(consentLock) {
            if (collectionEnabled && DiagnosticsSanitizer.isApprovedTraceName(name.wireName)) {
                SanitizingTrace(reporter.startTrace(name.wireName), consentGeneration)
            } else {
                DisabledTrace
            }
        }

    override fun setCollectionEnabled(enabled: Boolean) {
        synchronized(consentLock) {
            if (collectionEnabled && !enabled) {
                consentGeneration++
                collectionEnabled = false
            }
            reporter.setCollectionEnabled(enabled)
            collectionEnabled = enabled
        }
    }

    internal fun recordNonFatalInternal(
        throwable: Throwable,
        category: DiagnosticsErrorCategory,
        rawAttributes: Map<String, String>,
    ) {
        if (throwable is CancellationException) return
        synchronized(consentLock) {
            if (!collectionEnabled) return
            val sanitizedThrowable = DiagnosticsSanitizer.sanitizeThrowable(throwable, category)
            val sanitizedAttributes = DiagnosticsSanitizer.sanitizeAttributes(rawAttributes)
            reporter.recordException(sanitizedThrowable, sanitizedAttributes)
        }
    }

    private object DisabledTrace : DiagnosticsTrace {
        override fun putAttribute(attribute: DiagnosticsAttribute) = Unit

        override fun stop() = Unit
    }

    internal inner class SanitizingTrace(
        traceReporter: DiagnosticsTraceReporter,
        private val startedGeneration: Long,
    ) : DiagnosticsTrace {
        private var traceReporter: DiagnosticsTraceReporter? = traceReporter
        private val recordedKeys = linkedSetOf<String>()

        private fun hasConsent(): Boolean = collectionEnabled && startedGeneration == consentGeneration

        override fun putAttribute(attribute: DiagnosticsAttribute) {
            putRawAttributeInternal(attribute.key.wireKey, attribute.wireValue)
        }

        internal fun putRawAttributeInternal(
            key: String,
            value: String,
        ) {
            synchronized(consentLock) {
                if (!hasConsent()) traceReporter = null
                val activeReporter = traceReporter ?: return
                val (sanitizedKey, sanitizedValue) = DiagnosticsSanitizer.sanitizeAttribute(key, value) ?: return
                if (sanitizedKey in recordedKeys || recordedKeys.size < DiagnosticsSanitizer.MAX_ATTRIBUTES) {
                    recordedKeys.add(sanitizedKey)
                    activeReporter.putAttribute(sanitizedKey, sanitizedValue)
                }
            }
        }

        override fun stop() {
            synchronized(consentLock) {
                val activeReporter = traceReporter
                traceReporter = null
                // The SDK's stop queues a measurement. Drop revoked handles to discard their duration and attributes.
                if (hasConsent()) activeReporter?.stop()
            }
        }
    }
}
