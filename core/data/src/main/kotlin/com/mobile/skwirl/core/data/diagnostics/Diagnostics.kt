package com.mobile.skwirl.core.data.diagnostics

/**
 * Operational observability boundary (SPEC §9.1, ADR-0006).
 *
 * Lives in `:core:data` with zero Firebase dependencies so data repositories can record traces and unexpected
 * non-fatals while `:core:domain` stays pure Kotlin. `:app` binds [NoOpDiagnostics] by default and binds the
 * Firebase implementation only when `app/google-services.json` is present at build time.
 *
 * Privacy is a hard gate: callers must never pass raw coordinates, search queries, addresses, user identifiers,
 * route geometries or credentials in trace names, custom keys or attributes.
 */
interface Diagnostics {
    /** True when a telemetry backend is wired into this build; false for the credential-free no-op build. */
    val isConfigured: Boolean

    /**
     * Records an actionable unexpected non-fatal exception with low-cardinality sanitized [attributes].
     * Expected network/permission failures and coroutine cancellations must not be reported here.
     */
    fun recordNonFatal(
        throwable: Throwable,
        attributes: Map<String, String> = emptyMap(),
    )

    /** Starts a custom performance trace. Callers must call [DiagnosticsTrace.stop] on completion or cancellation. */
    fun startTrace(name: String): DiagnosticsTrace

    /**
     * Enables or disables runtime telemetry collection (Crashlytics and Performance Monitoring).
     * Collection starts disabled via manifest metadata until the user explicitly opts in (W-018).
     */
    fun setCollectionEnabled(enabled: Boolean)
}

/** Handle for an active custom performance trace. */
interface DiagnosticsTrace {
    /** Attaches a low-cardinality sanitized attribute (Firebase limits: <= 5 per trace, key <= 40, value <= 100). */
    fun putAttribute(
        key: String,
        value: String,
    )

    /** Stops the trace. Repeated calls are ignored. */
    fun stop()
}

/**
 * Runs [block] inside a named trace and guarantees [DiagnosticsTrace.stop] on normal return, error or cancellation
 * without swallowing exceptions. Works in both suspending and non-suspending call sites.
 */
inline fun <T> Diagnostics.trace(
    name: String,
    attributes: Map<String, String> = emptyMap(),
    block: (DiagnosticsTrace) -> T,
): T {
    val activeTrace = startTrace(name)
    attributes.forEach { (key, value) -> activeTrace.putAttribute(key, value) }
    return try {
        block(activeTrace)
    } finally {
        activeTrace.stop()
    }
}

/** Default [Diagnostics] used when no Firebase configuration is present at build time and in tests. */
object NoOpDiagnostics : Diagnostics {
    override val isConfigured: Boolean = false

    override fun recordNonFatal(
        throwable: Throwable,
        attributes: Map<String, String>,
    ) = Unit

    override fun startTrace(name: String): DiagnosticsTrace = NoOpTrace

    override fun setCollectionEnabled(enabled: Boolean) = Unit

    private object NoOpTrace : DiagnosticsTrace {
        override fun putAttribute(
            key: String,
            value: String,
        ) = Unit

        override fun stop() = Unit
    }
}
