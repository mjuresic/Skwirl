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
 * Privacy-enforcing [Diagnostics] adapter that sanitizes every throwable and filters every attribute against
 * [DiagnosticsSanitizer] before delegating to [reporter].
 */
class SanitizingDiagnostics(
    private val reporter: DiagnosticsReporter,
) : Diagnostics {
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

    override fun startTrace(name: DiagnosticsTraceName): DiagnosticsTrace = SanitizingTrace(reporter.startTrace(name.wireName))

    override fun setCollectionEnabled(enabled: Boolean) {
        reporter.setCollectionEnabled(enabled)
    }

    internal fun recordNonFatalInternal(
        throwable: Throwable,
        category: DiagnosticsErrorCategory,
        rawAttributes: Map<String, String>,
    ) {
        if (throwable is CancellationException) return
        val sanitizedThrowable = DiagnosticsSanitizer.sanitizeThrowable(throwable, category)
        val sanitizedAttributes = DiagnosticsSanitizer.sanitizeAttributes(rawAttributes)
        reporter.recordException(sanitizedThrowable, sanitizedAttributes)
    }

    internal class SanitizingTrace(
        private val traceReporter: DiagnosticsTraceReporter,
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
            val sanitized = if (stopped.get()) null else DiagnosticsSanitizer.sanitizeAttribute(key, value)
            if (sanitized != null) {
                synchronized(recordedKeys) {
                    val canRecord =
                        !stopped.get() &&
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
