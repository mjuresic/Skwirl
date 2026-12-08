package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.runtime.snapshots.Snapshot
import com.mobile.skwirl.core.domain.place.Place
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** The hand-over of a chosen place from search to the Weather home (W-011 review item 2). */
@OptIn(ExperimentalCoroutinesApi::class)
class PlaceSelectionHandoffTest {
    private val handoff = PlaceSelectionHandoff()

    private fun deliver(place: Place) {
        handoff.deliver(place)
        Snapshot.sendApplyNotifications()
    }

    @Test
    fun aPlaceDeliveredWhileThePreviousOneIsTakenIsNotStranded() =
        runTest(UnconfinedTestDispatcher()) {
            val shown = mutableListOf<Place>()
            backgroundScope.launch {
                handoff.deliveries.collect { place ->
                    shown += place
                    // A second pick lands in the same frame as the first one is taken.
                    if (place == SearchSamples.split) handoff.deliver(SearchSamples.krka)
                }
            }

            deliver(SearchSamples.split)
            runCurrent()
            Snapshot.sendApplyNotifications()
            runCurrent()

            assertEquals(listOf(SearchSamples.split, SearchSamples.krka), shown)
            assertFalse(handoff.hasPending)
        }

    @Test
    fun theLatestOfSeveralDeliveriesWins() =
        runTest(UnconfinedTestDispatcher()) {
            handoff.deliver(SearchSamples.split)
            handoff.deliver(SearchSamples.rijeka)
            handoff.deliver(SearchSamples.krkIsland)
            val shown = mutableListOf<Place>()

            backgroundScope.launch { handoff.deliveries.collect { shown += it } }
            runCurrent()

            assertEquals(listOf(SearchSamples.krkIsland), shown)
        }

    @Test
    fun theSamePlaceDeliveredTwiceIsShownTwice() =
        runTest(UnconfinedTestDispatcher()) {
            val shown = mutableListOf<Place>()
            backgroundScope.launch { handoff.deliveries.collect { shown += it } }

            deliver(SearchSamples.split)
            runCurrent()
            deliver(SearchSamples.split)
            runCurrent()

            assertEquals(listOf(SearchSamples.split, SearchSamples.split), shown)
        }
}
