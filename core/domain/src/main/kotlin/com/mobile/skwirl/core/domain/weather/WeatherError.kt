package com.mobile.skwirl.core.domain.weather

import java.time.Duration

/**
 * Classifies transport-level failures so UI can distinguish offline states from transient timeouts or connection errors.
 */
enum class NetworkFailureKind {
    OFFLINE,
    TIMEOUT,
    CONNECTION,
}

/**
 * Explicit typed errors for weather forecast and place search operations. Domain contracts return these via
 * [com.mobile.skwirl.core.domain.result.DomainResult] rather than throwing exceptions for control flow.
 */
sealed interface WeatherError {
    data class Network(
        val kind: NetworkFailureKind = NetworkFailureKind.CONNECTION,
        val detail: String? = null,
    ) : WeatherError

    data class Http(
        val statusCode: Int,
        val detail: String? = null,
    ) : WeatherError {
        val isServerError: Boolean
            get() = statusCode in SERVER_ERROR_MIN..SERVER_ERROR_MAX

        private companion object {
            const val SERVER_ERROR_MIN = 500
            const val SERVER_ERROR_MAX = 599
        }
    }

    data class Parse(
        val detail: String? = null,
    ) : WeatherError

    data class RateLimited(
        val retryAfter: Duration? = null,
        val detail: String? = null,
    ) : WeatherError

    data class NotFound(
        val detail: String? = null,
    ) : WeatherError

    data class Unknown(
        val detail: String? = null,
    ) : WeatherError
}
