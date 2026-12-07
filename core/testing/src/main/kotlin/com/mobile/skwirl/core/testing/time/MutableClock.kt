package com.mobile.skwirl.core.testing.time

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicReference

/**
 * Deterministic mutable [Clock] for unit tests. Views created via [withZone] share the same instant reference so
 * advancing the clock updates every consumer consistently.
 */
class MutableClock private constructor(
    private val currentInstant: AtomicReference<Instant>,
    private val zoneId: ZoneId,
) : Clock() {
    constructor(
        initialInstant: Instant = DEFAULT_INSTANT,
        zone: ZoneId = ZoneOffset.UTC,
    ) : this(AtomicReference(initialInstant), zone)

    override fun getZone(): ZoneId = zoneId

    override fun withZone(zone: ZoneId): Clock =
        if (zone == zoneId) {
            this
        } else {
            MutableClock(currentInstant, zone)
        }

    override fun instant(): Instant = currentInstant.get()

    fun setInstant(instant: Instant) {
        currentInstant.set(instant)
    }

    fun advanceBy(duration: Duration) {
        currentInstant.updateAndGet { it.plus(duration) }
    }

    companion object {
        val DEFAULT_INSTANT: Instant = Instant.parse("2026-06-15T12:00:00Z")
    }
}
