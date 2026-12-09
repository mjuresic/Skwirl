package com.mobile.skwirl.core.data.diagnostics

/**
 * Operational observability boundary (SPEC §9.1, ADR-0006).
 *
 * Lives in `:core:data` with zero Firebase dependencies so data repositories can record traces and unexpected
 * non-fatals while `:core:domain` stays pure Kotlin. `:app` binds [NoOpDiagnostics] by default and binds the
 * Firebase-backed [SanitizingDiagnostics] only when `app/google-services.json` (or `-Pskwirl.googleServicesFile`)
 * is present at build time.
 *
 * Privacy is enforced structurally: trace names and attributes are restricted to compile-time allow-lists
 * ([DiagnosticsTraceName], [DiagnosticsAttribute]), and non-fatal exceptions are stripped of messages and cause
 * messages before reaching any reporting SDK.
 */
interface Diagnostics {
    /** True when a telemetry backend is wired into this build; false for the credential-free no-op build. */
    val isConfigured: Boolean

    /**
     * Records an actionable unexpected non-fatal exception with a low-cardinality [category] and allow-listed
     * [attributes]. Implementations must strip all exception and cause messages before forwarding to any SDK,
     * and must ignore coroutine cancellations.
     */
    fun recordNonFatal(
        throwable: Throwable,
        category: DiagnosticsErrorCategory = DiagnosticsErrorCategory.UNKNOWN,
        attributes: Set<DiagnosticsAttribute> = emptySet(),
    )

    /** Starts an approved custom performance trace. Callers must call [DiagnosticsTrace.stop] on completion/cancel. */
    fun startTrace(name: DiagnosticsTraceName): DiagnosticsTrace

    /**
     * Enables or disables runtime telemetry collection (Crashlytics and Performance Monitoring).
     * Collection starts disabled via manifest metadata until the user explicitly opts in (W-018).
     */
    fun setCollectionEnabled(enabled: Boolean)
}

/** Handle for an active custom performance trace. */
interface DiagnosticsTrace {
    /** Attaches an allow-listed low-cardinality attribute (Firebase enforces <= 5 attributes per trace). */
    fun putAttribute(attribute: DiagnosticsAttribute)

    /** Stops the trace. Repeated calls are ignored. */
    fun stop()
}

/** Approved custom performance traces from SPEC §9.1. */
enum class DiagnosticsTraceName(
    val wireName: String,
) {
    WEATHER_DASHBOARD_LOAD("weather_dashboard_load"),
    CITY_SEARCH_RESPONSE("city_search_response"),
    ROUTE_PLAN_LOAD("route_plan_load"),
    ROUTE_WEATHER_EVALUATION("route_weather_evaluation"),
    MAP_READY("map_ready"),
    TRIP_MONITOR_INITIALIZATION("trip_monitor_initialization"),
}

/** Approved low-cardinality attribute keys (<= 40 chars, snake_case). */
enum class DiagnosticsAttributeKey(
    val wireKey: String,
) {
    OUTCOME("outcome"),
    SOURCE("source"),
    CACHE_HIT("cache_hit"),
    CATEGORY("category"),
    STAGE("stage"),
    RESULT_COUNT_BUCKET("result_count_bucket"),
}

/** Approved low-cardinality outcome values. */
enum class DiagnosticsOutcome(
    val wireValue: String,
) {
    SUCCESS("success"),
    EMPTY("empty"),
    CANCELLED("cancelled"),
    ERROR("error"),
    TIMEOUT("timeout"),
    OFFLINE("offline"),
    NETWORK_ERROR("network_error"),
    HTTP_ERROR("http_error"),
    PARSE_ERROR("parse_error"),
    RATE_LIMITED("rate_limited"),
    NOT_FOUND("not_found"),
    UNKNOWN_ERROR("unknown_error"),
}

/** Approved low-cardinality search result count buckets. */
enum class DiagnosticsResultCountBucket(
    val wireValue: String,
) {
    ZERO("0"),
    ONE_TO_FIVE("1-5"),
    SIX_PLUS("6+"),
    ;

    companion object {
        private const val SMALL_RESULT_MAX = 5

        fun fromCount(count: Int): DiagnosticsResultCountBucket =
            when {
                count <= 0 -> ZERO
                count <= SMALL_RESULT_MAX -> ONE_TO_FIVE
                else -> SIX_PLUS
            }
    }
}

/** Approved low-cardinality data source values. */
enum class DiagnosticsSource(
    val wireValue: String,
) {
    CACHE("cache"),
    NETWORK("network"),
    CACHE_AND_NETWORK("cache_and_network"),
    FIXTURE("fixture"),
    LOCAL("local"),
}

/** Approved low-cardinality non-fatal failure categories. */
enum class DiagnosticsErrorCategory(
    val wireValue: String,
) {
    NETWORK("network"),
    SERIALIZATION("serialization"),
    DATABASE("database"),
    MAP("map"),
    LOCATION("location"),
    TRIP_MONITOR("trip_monitor"),
    UNKNOWN("unknown"),
}

/** Approved low-cardinality operation stage values. */
enum class DiagnosticsStage(
    val wireValue: String,
) {
    INIT("init"),
    FETCH("fetch"),
    PARSE("parse"),
    PERSIST("persist"),
    EVALUATE("evaluate"),
    RENDER("render"),
}

/**
 * Compile-time allow-listed low-cardinality diagnostic attributes.
 *
 * Free-form strings are deliberately excluded so raw coordinates, search queries, addresses, user identifiers,
 * route geometries or credentials cannot enter telemetry.
 */
sealed interface DiagnosticsAttribute {
    val key: DiagnosticsAttributeKey
    val wireValue: String

    data class Outcome(
        val value: DiagnosticsOutcome,
    ) : DiagnosticsAttribute {
        override val key: DiagnosticsAttributeKey = DiagnosticsAttributeKey.OUTCOME
        override val wireValue: String = value.wireValue
    }

    data class Source(
        val value: DiagnosticsSource,
    ) : DiagnosticsAttribute {
        override val key: DiagnosticsAttributeKey = DiagnosticsAttributeKey.SOURCE
        override val wireValue: String = value.wireValue
    }

    data class CacheHit(
        val hit: Boolean,
    ) : DiagnosticsAttribute {
        override val key: DiagnosticsAttributeKey = DiagnosticsAttributeKey.CACHE_HIT
        override val wireValue: String = hit.toString()
    }

    data class Category(
        val value: DiagnosticsErrorCategory,
    ) : DiagnosticsAttribute {
        override val key: DiagnosticsAttributeKey = DiagnosticsAttributeKey.CATEGORY
        override val wireValue: String = value.wireValue
    }

    data class Stage(
        val value: DiagnosticsStage,
    ) : DiagnosticsAttribute {
        override val key: DiagnosticsAttributeKey = DiagnosticsAttributeKey.STAGE
        override val wireValue: String = value.wireValue
    }

    data class ResultCountBucket(
        val value: DiagnosticsResultCountBucket,
    ) : DiagnosticsAttribute {
        override val key: DiagnosticsAttributeKey = DiagnosticsAttributeKey.RESULT_COUNT_BUCKET
        override val wireValue: String = value.wireValue
    }
}

/**
 * Runs [block] inside an approved named trace and guarantees [DiagnosticsTrace.stop] on normal return, error or
 * cancellation without swallowing exceptions. Works in both suspending and non-suspending call sites.
 */
inline fun <T> Diagnostics.trace(
    name: DiagnosticsTraceName,
    attributes: Set<DiagnosticsAttribute> = emptySet(),
    block: (DiagnosticsTrace) -> T,
): T {
    val activeTrace = startTrace(name)
    attributes.forEach(activeTrace::putAttribute)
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
        category: DiagnosticsErrorCategory,
        attributes: Set<DiagnosticsAttribute>,
    ) = Unit

    override fun startTrace(name: DiagnosticsTraceName): DiagnosticsTrace = NoOpTrace

    override fun setCollectionEnabled(enabled: Boolean) = Unit

    private object NoOpTrace : DiagnosticsTrace {
        override fun putAttribute(attribute: DiagnosticsAttribute) = Unit

        override fun stop() = Unit
    }
}
