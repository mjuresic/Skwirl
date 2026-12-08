package com.mobile.skwirl.feature.weather.location

import app.cash.turbine.test
import com.mobile.skwirl.core.domain.location.LocationResult
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.feature.weather.dashboard.MainDispatcherRule
import com.mobile.skwirl.feature.weather.search.Split
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class CurrentLocationViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val harness = LocationHarness()

    private fun TestScope.collectChosen(viewModel: CurrentLocationViewModel): List<Place> {
        val chosen = mutableListOf<Place>()
        backgroundScope.launch { viewModel.chosen.collect { chosen += it } }
        return chosen
    }

    private fun CurrentLocationViewModel.startGranted() = start(granted = true, showRationale = false)

    private val zagrebHere =
        Place("Zagreb", ZoneId.of("Europe/Zagreb"), Fix.coordinates, region = "City of Zagreb", country = "Croatia")

    @Test
    fun aFixIsNamedSelectedAndKeptOutOfRecents() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            val chosen = collectChosen(viewModel)

            assertFalse(viewModel.startGranted())
            assertEquals(CurrentLocationState.LOCATING, viewModel.state.value)
            runCurrent()
            harness.provider.answer(Fix)
            runCurrent()

            assertEquals(CurrentLocationState.IDLE, viewModel.state.value)
            assertEquals(zagrebHere, harness.library.selected.value)
            assertEquals(listOf(zagrebHere), chosen)
            assertEquals(emptyList<Place>(), harness.library.recent.value)
            assertEquals(listOf(Fix.coordinates), harness.geocoder.asked)
        }

    @Test
    fun withoutATownNameTheLabelCarriesTheTimeOfTheFix() =
        runTest(main.dispatcher) {
            harness.geocoder.name = null
            harness.provider.immediate = Fix
            harness.library.selected.value = null

            harness.viewModel().startGranted()
            runCurrent()

            assertEquals(
                "Current location (14:20)",
                harness.library.selected.value
                    ?.name,
            )
            assertEquals(
                null,
                harness.library.selected.value
                    ?.region,
            )
        }

    @Test
    fun aDeviceClockFromAnotherCountryDoesNotShiftThePlacesHours() =
        runTest(main.dispatcher) {
            harness.deviceZone = ZoneId.of("America/Los_Angeles")
            harness.provider.immediate = Fix

            harness.viewModel().startGranted()
            runCurrent()

            assertEquals(
                ZoneId.of("Europe/Zagreb"),
                harness.library.selected.value
                    ?.timeZone,
            )
        }

    @Test
    fun withoutPermissionTheSystemIsAskedOncePerTapAndNeverByItself() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()

            assertTrue(viewModel.start(granted = false, showRationale = false))
            viewModel.onPermissionResult(granted = false, showRationale = true)
            assertEquals(CurrentLocationState.DENIED, viewModel.state.value)
            // Coming back to the screen changes nothing and asks nothing.
            viewModel.onResume(granted = false, locationEnabled = true)
            runCurrent()
            assertEquals(CurrentLocationState.DENIED, viewModel.state.value)
            assertEquals(0, harness.provider.calls)

            // The next tap explains first; only "Continue" leads to the dialog.
            assertFalse(viewModel.start(granted = false, showRationale = true))
            assertEquals(CurrentLocationState.RATIONALE, viewModel.state.value)
            assertTrue(viewModel.acceptRationale())
            assertFalse(viewModel.acceptRationale())
            viewModel.onPermissionResult(granted = false, showRationale = false)
            assertEquals(CurrentLocationState.PERMANENTLY_DENIED, viewModel.state.value)
            assertEquals(0, harness.provider.calls)
        }

    @Test
    fun grantingInTheDialogLocates() =
        runTest(main.dispatcher) {
            harness.provider.immediate = Fix
            val viewModel = harness.viewModel()

            viewModel.start(granted = false, showRationale = false)
            viewModel.onPermissionResult(granted = true, showRationale = false)
            runCurrent()

            assertEquals(zagrebHere, harness.library.selected.value)
        }

    @Test
    fun aGrantDeliveredToARecreatedProcessStillLocates() =
        runTest(main.dispatcher) {
            harness.provider.immediate = Fix

            harness.viewModel().onPermissionResult(granted = true, showRationale = false)
            runCurrent()

            assertEquals(zagrebHere, harness.library.selected.value)
        }

    @Test
    fun everyFailureHasItsOwnStateAndSelectsNothing() =
        runTest(main.dispatcher) {
            val expected =
                mapOf(
                    // Revoked while the app was running.
                    LocationResult.PermissionDenied to CurrentLocationState.DENIED,
                    LocationResult.PermanentlyDenied to CurrentLocationState.PERMANENTLY_DENIED,
                    LocationResult.Disabled to CurrentLocationState.DISABLED,
                    LocationResult.Timeout to CurrentLocationState.TIMED_OUT,
                    LocationResult.Unavailable to CurrentLocationState.UNAVAILABLE,
                )
            val viewModel = harness.viewModel()
            expected.forEach { (result, state) ->
                harness.provider.immediate = result
                viewModel.startGranted()
                runCurrent()
                assertEquals(state, viewModel.state.value)
            }
            assertEquals(null, harness.library.selected.value)
        }

    @Test
    fun retryAfterATimeoutCanSucceed() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            viewModel.startGranted()
            runCurrent()
            harness.provider.answer(LocationResult.Timeout)
            runCurrent()

            viewModel.startGranted()
            runCurrent()
            harness.provider.answer(Fix)
            runCurrent()

            assertEquals(zagrebHere, harness.library.selected.value)
        }

    @Test
    fun aLateFixNeverReplacesAPlaceChosenMeanwhile() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            val chosen = collectChosen(viewModel)
            viewModel.startGranted()
            runCurrent()

            harness.library.choose(Split)
            harness.provider.answer(Fix)
            runCurrent()

            assertEquals(Split, harness.library.selected.value)
            assertEquals(emptyList<Place>(), chosen)
            assertEquals(CurrentLocationState.IDLE, viewModel.state.value)
        }

    @Test
    fun aChoiceMadeWhileThePermissionDialogWasOpenAlsoWins() =
        runTest(main.dispatcher) {
            harness.provider.immediate = Fix
            val viewModel = harness.viewModel()
            viewModel.start(granted = false, showRationale = false)

            harness.library.choose(Split)
            viewModel.onPermissionResult(granted = true, showRationale = false)
            runCurrent()

            assertEquals(Split, harness.library.selected.value)
        }

    @Test
    fun cancelStopsTheRequestAndSelectsNothing() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            viewModel.startGranted()
            runCurrent()

            viewModel.cancel()
            runCurrent()
            harness.provider.answer(Fix)
            runCurrent()

            assertEquals(1, harness.provider.cancellations)
            assertEquals(CurrentLocationState.IDLE, viewModel.state.value)
            assertEquals(null, harness.library.selected.value)
        }

    @Test
    fun cancelDropsASuccessNobodySawYet() =
        runTest(main.dispatcher) {
            harness.provider.immediate = Fix
            val viewModel = harness.viewModel()
            viewModel.startGranted()
            runCurrent()

            viewModel.cancel()

            viewModel.chosen.test { expectNoEvents() }
        }

    @Test
    fun aSecondTapWhileLocatingStartsNothingNew() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            viewModel.startGranted()
            runCurrent()

            assertFalse(viewModel.startGranted())
            assertFalse(viewModel.start(granted = false, showRationale = false))
            runCurrent()

            assertEquals(1, harness.provider.calls)
        }

    @Test
    fun returningFromSettingsDropsOnlyAMessageThatWasFixed() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            harness.provider.immediate = LocationResult.Disabled
            viewModel.startGranted()
            runCurrent()

            viewModel.onResume(granted = true, locationEnabled = false)
            assertEquals(CurrentLocationState.DISABLED, viewModel.state.value)
            viewModel.onResume(granted = true, locationEnabled = true)
            assertEquals(CurrentLocationState.IDLE, viewModel.state.value)

            viewModel.start(granted = false, showRationale = false)
            viewModel.onPermissionResult(granted = false, showRationale = false)
            viewModel.onResume(granted = true, locationEnabled = true)
            assertEquals(CurrentLocationState.IDLE, viewModel.state.value)
            assertEquals("never locates on its own", 1, harness.provider.calls)
        }

    @Test
    fun aFailedWriteKeepsTheSelectionAndReportsNothingAsChosen() =
        runTest(main.dispatcher) {
            harness.library.failWrites = true
            harness.provider.immediate = Fix
            val viewModel = harness.viewModel()
            viewModel.chosen.test {
                viewModel.startGranted()
                runCurrent()
                expectNoEvents()
            }
            assertEquals(CurrentLocationState.IDLE, viewModel.state.value)
            assertEquals(null, harness.library.selected.value)
        }
}
