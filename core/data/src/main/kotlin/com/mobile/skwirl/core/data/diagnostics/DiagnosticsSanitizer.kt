package com.mobile.skwirl.core.data.diagnostics

import java.util.IdentityHashMap

/**
 * Synthetic throwable handed to telemetry backends in place of the original exception (SPEC §9.1, ADR-0006).
 *
 * Retains only the failure category, original exception class names and stack frames. Original exception messages,
 * cause messages and suppressed exceptions are stripped so URLs with coordinates, queries or PII can never leak.
 */
class SanitizedNonFatalException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

/** Pure sanitization helpers enforcing the SPEC §9.1 privacy hard gate before any telemetry SDK call. */
object DiagnosticsSanitizer {
    /** Firebase Performance Monitoring enforces a maximum of 5 custom attributes per trace. */
    const val MAX_ATTRIBUTES: Int = 5

    /** Upper bound on cause-chain depth when rebuilding sanitized throwables. */
    const val MAX_CAUSE_DEPTH: Int = 10

    val APPROVED_TRACE_NAMES: Set<String> =
        DiagnosticsTraceName.entries.mapTo(linkedSetOf(), DiagnosticsTraceName::wireName)

    val APPROVED_ATTRIBUTES: Map<String, Set<String>> =
        mapOf(
            DiagnosticsAttributeKey.OUTCOME.wireKey to
                DiagnosticsOutcome.entries.mapTo(linkedSetOf(), DiagnosticsOutcome::wireValue),
            DiagnosticsAttributeKey.SOURCE.wireKey to
                DiagnosticsSource.entries.mapTo(linkedSetOf(), DiagnosticsSource::wireValue),
            DiagnosticsAttributeKey.CACHE_HIT.wireKey to setOf("true", "false"),
            DiagnosticsAttributeKey.CATEGORY.wireKey to
                DiagnosticsErrorCategory.entries.mapTo(linkedSetOf(), DiagnosticsErrorCategory::wireValue),
            DiagnosticsAttributeKey.STAGE.wireKey to
                DiagnosticsStage.entries.mapTo(linkedSetOf(), DiagnosticsStage::wireValue),
            DiagnosticsAttributeKey.RESULT_COUNT_BUCKET.wireKey to
                DiagnosticsResultCountBucket.entries.mapTo(linkedSetOf(), DiagnosticsResultCountBucket::wireValue),
        )

    /**
     * Rebuilds [throwable] and its cause chain into [SanitizedNonFatalException] instances containing only the
     * [category], original class names and stack frames. Never reads or forwards any `Throwable.message`,
     * `localizedMessage`, `toString()` or suppressed exceptions.
     */
    fun sanitizeThrowable(
        throwable: Throwable,
        category: DiagnosticsErrorCategory = DiagnosticsErrorCategory.UNKNOWN,
    ): SanitizedNonFatalException =
        rebuildChain(
            current = throwable,
            rootCategory = category,
            depth = 0,
            visited = IdentityHashMap(),
        )

    /** Returns `key to value` if both key and value are in [APPROVED_ATTRIBUTES]; otherwise returns `null`. */
    fun sanitizeAttribute(
        key: String,
        value: String,
    ): Pair<String, String>? {
        val allowedValues = APPROVED_ATTRIBUTES[key] ?: return null
        return if (value in allowedValues) key to value else null
    }

    /**
     * Filters [raw] to approved key/value pairs only (dropping any unapproved key or value) and caps the result
     * at [MAX_ATTRIBUTES] entries while preserving insertion order.
     */
    fun sanitizeAttributes(raw: Map<String, String>): Map<String, String> {
        val result = linkedMapOf<String, String>()
        raw.forEach { (key, value) ->
            val sanitized = sanitizeAttribute(key, value)
            if (sanitized != null && (sanitized.first in result || result.size < MAX_ATTRIBUTES)) {
                result[sanitized.first] = sanitized.second
            }
        }
        return result
    }

    fun isApprovedTraceName(name: String): Boolean = name in APPROVED_TRACE_NAMES

    private fun rebuildChain(
        current: Throwable,
        rootCategory: DiagnosticsErrorCategory?,
        depth: Int,
        visited: IdentityHashMap<Throwable, Boolean>,
    ): SanitizedNonFatalException {
        visited[current] = true
        val nextCause = current.cause
        val sanitizedCause =
            if (nextCause != null && depth < MAX_CAUSE_DEPTH && !visited.containsKey(nextCause)) {
                rebuildChain(
                    current = nextCause,
                    rootCategory = null,
                    depth = depth + 1,
                    visited = visited,
                )
            } else {
                null
            }
        val className = current.javaClass.name
        val sanitizedMessage =
            if (rootCategory != null) {
                "${rootCategory.wireValue}:$className"
            } else {
                className
            }
        return SanitizedNonFatalException(
            message = sanitizedMessage,
            cause = sanitizedCause,
        ).apply {
            stackTrace = current.stackTrace
        }
    }
}
