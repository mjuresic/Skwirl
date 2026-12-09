package com.mobile.skwirl.core.data.diagnostics

import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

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
    private val collectionEnabled = AtomicBoolean(initialCollectionEnabled)

    override val isConfigured: Boolean = true

    override fun recordNonFatal(
        throwable: Throwable,
        category: DiagnosticsErrorCategory,
        attributes: Set<DiagnosticsAttribute>,
    ) {
        if (!collectionEnabled.get()) return
        val raw = linkedMapOf<String, String>()
        attributes.forEach { attribute ->
            raw[attribute.key.wireKey] = attribute.wireValue
        }
        // The explicit category always wins over a conflicting Category attribute.
        raw[DiagnosticsAttributeKey.CATEGORY.wireKey] = category.wireValue
        recordNonFatalInternal(throwable, category, raw)
    }

    override fun startTrace(name: DiagnosticsTraceName): DiagnosticsTrace {
        if (!collectionEnabled.get() || !DiagnosticsSanitizer.isApprovedTraceName(name.wireName)) {
            return DisabledTrace
        }
        return SanitizingTrace(reporter.startTrace(name.wireName), collectionEnabled)
    }

    override fun setCollectionEnabled(enabled: Boolean) {
        collectionEnabled.set(enabled)
        reporter.setCollectionEnabled(enabled)
    }

    internal fun recordNonFatalInternal(
        throwable: Throwable,
        category: DiagnosticsErrorCategory,
        rawAttributes: Map<String, String>,
    ) {
        if (throwable is CancellationException || !collectionEnabled.get()) return
        val sanitizedThrowable = DiagnosticsSanitizer.sanitizeThrowable(throwable, category)
        val sanitizedAttributes = DiagnosticsSanitizer.sanitizeAttributes(rawAttributes)
        reporter.recordException(sanitizedThrowable, sanitizedAttributes)
    }

    private object DisabledTrace : DiagnosticsTrace {
        override fun putAttribute(attribute: DiagnosticsAttribute) = Unit

        override fun stop() = Unit
    }

    internal class SanitizingTrace(
        private val traceReporter: DiagnosticsTraceReporter,
        private val collectionEnabled: AtomicBoolean,
    ) : DiagnosticsTrace {
        private val stopped = AtomicBoolean(false)
        private val recordedKeys = linkedSetOf<String>()

        override fun putAttribute(attribute: DiagnosticsAttribute) {
            putRawAttributeInternal(attribute.key.wireKey, attribute.wireValue)
        }

        internal fun putRawAttributeInternal(
            key: String,
            value: String,
        ) {
            val sanitized =
                if (stopped.get() || !collectionEnabled.get()) {
                    null
                } else {
                    DiagnosticsSanitizer.sanitizeAttribute(key, value)
                }
            if (sanitized != null) {
                synchronized(recordedKeys) {
                    val canRecord =
                        !stopped.get() &&
                            collectionEnabled.get() &&
                            (sanitized.first in recordedKeys || recordedKeys.size < DiagnosticsSanitizer.MAX_ATTRIBUTES)
                    if (canRecord) {
                        recordedKeys.add(sanitized.first)
                        traceReporter.putAttribute(sanitized.first, sanitized.second)
                    }
                }
            }
        }

        override fun stop() {
            if (stopped.compareAndSet(false, true)) {
                traceReporter.stop()
            }
        }
    }
}
