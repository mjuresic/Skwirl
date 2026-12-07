package com.mobile.skwirl.core.domain.time

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Projects this UTC [Instant] to the local calendar [LocalDate] in [zone].
 */
fun Instant.toLocalDateIn(zone: ZoneId): LocalDate = atZone(zone).toLocalDate()

/**
 * Returns the UTC [Instant] corresponding to the start of the local hour bucket containing this [Instant] in [zone].
 *
 * Truncating the [java.time.ZonedDateTime] preserves the active [java.time.ZoneOffset] during fall-back DST overlaps
 * and aligns properly for non-whole-hour time zones (e.g. UTC+05:30).
 */
fun Instant.hourBucketStart(zone: ZoneId): Instant = atZone(zone).truncatedTo(ChronoUnit.HOURS).toInstant()

/**
 * Returns the current local calendar [LocalDate] in [zone] using this injected [Clock].
 */
fun Clock.currentLocalDate(zone: ZoneId): LocalDate = instant().toLocalDateIn(zone)

/**
 * Returns the UTC [Instant] at the start of the current local hour bucket in [zone] using this injected [Clock].
 */
fun Clock.currentHourBucket(zone: ZoneId): Instant = instant().hourBucketStart(zone)

/**
 * Returns the exact elapsed [Duration] of the local calendar [date] in [zone] (e.g. 23h on spring-forward DST days,
 * 25h on fall-back DST days, 23h30m / 24h30m for 30-minute DST transitions such as `Australia/Lord_Howe`, and 24h on
 * standard days).
 */
fun localCalendarDayDuration(
    date: LocalDate,
    zone: ZoneId,
): Duration {
    val start = date.atStartOfDay(zone).toInstant()
    val nextStart = date.plusDays(1).atStartOfDay(zone).toInstant()
    return Duration.between(start, nextStart)
}
