package com.mobile.skwirl.core.data.location

import android.app.Application
import android.location.Address
import android.location.Geocoder
import androidx.test.core.app.ApplicationProvider
import com.mobile.skwirl.core.domain.location.LocatedName
import com.mobile.skwirl.core.domain.place.Coordinates
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowGeocoder
import java.time.ZoneId
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PlatformReverseGeocoderTest {
    private val geocoder = Geocoder(ApplicationProvider.getApplicationContext<Application>(), Locale.UK)
    private val shadow: ShadowGeocoder = Shadow.extract(geocoder)
    private val centre = Coordinates.of(45.81, 15.98)

    @Before
    fun setUp() = ShadowGeocoder.setIsPresent(true)

    @After
    fun tearDown() = ShadowGeocoder.reset()

    private fun TestScope.adapter() = PlatformReverseGeocoder(StandardTestDispatcher(testScheduler)) { geocoder }

    private fun address(build: Address.() -> Unit) = Address(Locale.UK).apply(build)

    @Test
    fun onlyTownLevelFieldsAreUsed() =
        runTest {
            shadow.setFromLocation(
                listOf(
                    address {
                        featureName = "12"
                        thoroughfare = "Fixture Street"
                        locality = "Zagreb"
                        adminArea = "City of Zagreb"
                        countryName = "Croatia"
                        countryCode = "HR"
                    },
                ),
            )

            assertEquals(
                LocatedName("Zagreb", "City of Zagreb", "Croatia", listOf(ZoneId.of("Europe/Zagreb"))),
                adapter().nameAt(centre),
            )
        }

    @Test
    fun withoutALocalityTheSurroundingAreaNamesThePlaceAndAStreetNeverDoes() =
        runTest {
            shadow.setFromLocation(listOf(address { adminArea = "Fixture County" }))
            assertEquals(LocatedName("Fixture County", null, null), adapter().nameAt(centre))

            shadow.setFromLocation(listOf(address { thoroughfare = "Fixture Street" }))
            assertNull(adapter().nameAt(centre))
        }

    @Test
    fun noAnswerAnErrorOrNoGeocoderGiveNoName() =
        runTest {
            shadow.setFromLocation(emptyList())
            assertNull(adapter().nameAt(centre))

            shadow.setErrorMessage("fixture failure")
            assertNull(adapter().nameAt(centre))

            ShadowGeocoder.setIsPresent(false)
            assertNull(adapter().nameAt(centre))
        }
}
