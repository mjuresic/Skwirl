package com.mobile.skwirl.feature.journey.departure

import com.mobile.skwirl.core.domain.journey.JourneyEvaluation
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

private const val MINUTES_PER_SLOT = 30L

internal data class JourneyDepartureSelection(
    val evaluation: JourneyEvaluation,
    val slot: Int = 0,
    val evaluatedSlot: Int = 0,
    val committed: Boolean = true,
    val announcement: JourneyEvaluation? = null,
    val failed: Boolean = false,
)

internal fun departureSlotTime(
    anchor: Instant,
    slot: Int,
): Instant = anchor.plus(Duration.ofMinutes(slot * MINUTES_PER_SLOT))

internal fun departureSlotLocalTime(
    anchor: ZonedDateTime,
    slot: Int,
): ZonedDateTime? =
    try {
        departureSlotTime(anchor.toInstant(), slot).atZone(anchor.zone)
    } catch (_: DateTimeException) {
        null
    }
