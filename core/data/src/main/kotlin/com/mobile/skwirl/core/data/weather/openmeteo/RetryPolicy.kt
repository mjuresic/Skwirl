package com.mobile.skwirl.core.data.weather.openmeteo

import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

private const val DEFAULT_MAX_RETRIES = 2
private const val DEFAULT_BACKOFF_MILLIS = 500L
private const val DEFAULT_MAX_RETRY_AFTER_SECONDS = 10L

/**
 * Bounded retry for transient failures: at most [maxRetries] extra attempts with doubling backoff. A server's
 * Retry-After is never undercut, and one longer than [maxRetryAfter] ends retrying so the caller can show the error.
 */
internal data class RetryPolicy(
    val maxRetries: Int = DEFAULT_MAX_RETRIES,
    val initialBackoff: Duration = Duration.ofMillis(DEFAULT_BACKOFF_MILLIS),
    val maxRetryAfter: Duration = Duration.ofSeconds(DEFAULT_MAX_RETRY_AFTER_SECONDS),
) {
    /** The wait before the next attempt, or `null` to give up. */
    fun delayBeforeRetry(
        retriesSoFar: Int,
        retryAfter: Duration?,
    ): Duration? {
        val backoff = initialBackoff.multipliedBy(1L shl retriesSoFar)
        return when {
            retriesSoFar >= maxRetries -> null
            retryAfter == null -> backoff
            retryAfter > maxRetryAfter -> null
            else -> maxOf(backoff, retryAfter)
        }
    }
}

/** Reads a `Retry-After` header given as delay seconds or as an HTTP date; unreadable values are ignored. */
internal fun parseRetryAfter(
    header: String?,
    now: Instant,
): Duration? {
    val value = header?.trim().orEmpty()
    val seconds = value.toLongOrNull()
    return if (seconds != null) {
        Duration.ofSeconds(seconds).takeUnless { it.isNegative }
    } else {
        durationUntilHttpDate(value, now)
    }
}

private fun durationUntilHttpDate(
    value: String,
    now: Instant,
): Duration? =
    try {
        val date = ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
        maxOf(Duration.between(now, date), Duration.ZERO)
    } catch (expected: DateTimeParseException) {
        null
    }
