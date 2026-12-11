package com.mobile.skwirl.feature.journey.planner

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.feature.journey.route.near
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class JourneySearchTest {
    @Test
    fun debounceAndCancellationKeepOnlyCurrentSlotResults() =
        runTest {
            val calls = mutableListOf<Pair<String, String?>>()
            val repository =
                object : PlaceSearchRepository {
                    override suspend fun search(
                        query: String,
                        limit: Int,
                        language: String?,
                        near: Coordinates?,
                    ): DomainResult.Success<List<Place>> {
                        calls += query to language
                        return withContext(NonCancellable) {
                            if (query == "Kr") {
                                delay(1_000)
                                DomainResult.Success(listOf(testOrigin))
                            } else {
                                DomainResult.Success(listOf(testDestination))
                            }
                        }
                    }
                }
            val search = JourneySearch(repository, this)
            search.open(PlaceSlot.Origin)
            search.query("K", "hr")
            advanceTimeBy(300)
            assertEquals(emptyList<Pair<String, String?>>(), calls)
            search.query("Kr", "hr")
            advanceTimeBy(300)
            runCurrent()
            assertEquals(listOf("Kr" to "hr"), calls)

            search.open(PlaceSlot.Destination)
            search.query("Za", "hr", immediate = true)
            runCurrent()
            assertEquals(PlaceSlot.Destination, search.selection(testDestination))
            advanceTimeBy(1_000)
            runCurrent()
            assertNull(search.selection(testOrigin))
            assertEquals(PlaceSlot.Destination, search.selection(testDestination))
        }

    @Test
    fun resultsAreRankedAroundTheTripsStartAsItIsNow() =
        runTest {
            val asked = mutableListOf<Coordinates?>()
            val repository =
                object : PlaceSearchRepository {
                    override suspend fun search(
                        query: String,
                        limit: Int,
                        language: String?,
                        near: Coordinates?,
                    ): DomainResult.Success<List<Place>> {
                        asked += near
                        return DomainResult.Success(emptyList())
                    }
                }
            var origin: Place? = null
            val search = JourneySearch(repository, this) { origin?.coordinates }
            search.open(PlaceSlot.Destination)

            search.query("Vrh", "hr", immediate = true)
            runCurrent()
            origin = testOrigin
            search.query("Vrh", "hr", immediate = true)
            runCurrent()

            assertEquals(listOf(null, testOrigin.coordinates), asked)
        }
}
