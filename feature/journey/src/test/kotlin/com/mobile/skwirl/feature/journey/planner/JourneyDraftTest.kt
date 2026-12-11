package com.mobile.skwirl.feature.journey.planner

import com.mobile.skwirl.core.domain.journey.CheckpointSampler
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

internal val testDeparture: Instant = Instant.parse("2026-01-02T03:04:05.123456789Z")
internal val testOrigin = Place("Origin", ZoneOffset.UTC, Coordinates.of(0.0, 0.0))
internal val testStop = Place("Stop", ZoneOffset.UTC, Coordinates.of(0.0, 1.0))
internal val testDestination = Place("Destination", ZoneOffset.UTC, Coordinates.of(0.0, 2.0))

class JourneyDraftTest {
    @Test
    fun requiresAnExplicitPlaceForEveryAddedStop() {
        val draft = JourneyDraft(origin = testOrigin, stops = listOf(StopDraft(id = 1)), destination = testDestination)
        assertEquals(
            DomainResult.Failure(InputIssue(InputTarget.PlaceField(PlaceSlot.Stop(1)), InputProblem.MISSING_PLACE)),
            draft.toInputs(testDeparture),
        )
    }

    @Test
    fun rejectsIdenticalEndpointsAndAdjacentPoints() {
        val draft = JourneyDraft(origin = testOrigin, destination = testOrigin)
        assertEquals(
            DomainResult.Failure(InputIssue(InputTarget.PlaceField(PlaceSlot.Destination), InputProblem.SAME_ENDPOINTS)),
            draft.toInputs(testDeparture),
        )
        assertEquals(
            DomainResult.Failure(InputIssue(InputTarget.PlaceField(PlaceSlot.Stop(2)), InputProblem.ADJACENT_PLACES)),
            draft.copy(stops = listOf(StopDraft(2, testOrigin)), destination = testDestination).toInputs(testDeparture),
        )
    }

    @Test
    fun validatesWholeMinutesThroughTheDomainLimit() {
        val max = CheckpointSampler.MAX_STOP.toMinutes().toString()
        val draft = JourneyDraft(testOrigin, listOf(StopDraft(1, testStop, max)), testDestination)
        val success = draft.toInputs(testDeparture)
        check(success is DomainResult.Success)
        assertEquals(
            CheckpointSampler.MAX_STOP,
            success.value.stops
                .single()
                .dwell,
        )

        listOf("", "-1", "2.5", "9999999999999", (max.toLong() + 1).toString()).forEach { invalid ->
            val failure = draft.copy(stops = listOf(StopDraft(1, testStop, invalid))).toInputs(testDeparture)
            assertEquals(DomainResult.Failure(InputIssue(InputTarget.DurationField(1), InputProblem.INVALID_DURATION)), failure)
        }
        assertTrue(draft.copy(stops = listOf(StopDraft(1, testStop, "٣٠"))).toInputs(testDeparture) is DomainResult.Success)
    }
}
