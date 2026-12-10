package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.location.LocatedName
import com.mobile.skwirl.core.domain.place.Coordinates
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RouteTownsTest {
    private val asked = mutableListOf<Coordinates>()
    private var answer: LocatedName? = LocatedName("Delnice", "Primorje", "Hrvatska", locality = "Delnice")
    private val towns =
        RouteTowns(
            geocoder = { point ->
                asked += point
                answer
            },
            capacity = 2,
        )

    @Test
    fun aNameIsAskedOnceAtAboutAKilometre_andOnlyACoarsePointIsSent() =
        runBlocking {
            assertEquals("Delnice", towns.townAt(Coordinates.of(45.401_23, 14.799_87)))
            // Within the same 0.01° cell: no second lookup.
            assertEquals("Delnice", towns.townAt(Coordinates.of(45.4, 14.8)))
            assertEquals(listOf(Coordinates.of(45.4, 14.8)), asked)
        }

    @Test
    fun aRegionOrCountryAloneIsNoTown() =
        runBlocking {
            answer = LocatedName("Primorsko-goranska", null, "Hrvatska")
            assertNull(towns.townAt(Coordinates.of(45.4, 14.8)))
        }

    @Test
    fun aFailedLookupIsTriedAgain_andTheOldestNameIsForgotten() =
        runBlocking {
            val point = Coordinates.of(45.4, 14.8)
            answer = null
            assertNull(towns.townAt(point))
            answer = LocatedName("Delnice", null, null, locality = "Delnice")
            assertEquals("Delnice", towns.townAt(point))
            assertEquals(2, asked.size)

            towns.townAt(Coordinates.of(45.5, 15.0))
            towns.townAt(Coordinates.of(45.6, 15.1))
            // Capacity 2: the first name is gone and is asked again.
            towns.townAt(point)
            assertEquals(5, asked.size)
        }
}
