package com.mobile.skwirl.feature.weather.location

import android.Manifest
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.location.LocationResult
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.feature.weather.WeatherHomeScreen
import com.mobile.skwirl.feature.weather.dashboard.DashboardHarness
import com.mobile.skwirl.feature.weather.dashboard.DefaultPlaceProvider
import com.mobile.skwirl.feature.weather.search.PlaceSearchHarness
import com.mobile.skwirl.feature.weather.search.PlaceSearchViewModel
import com.mobile.skwirl.feature.weather.search.RecentSearches
import com.mobile.skwirl.feature.weather.search.ui.PlaceSearch
import com.mobile.skwirl.feature.weather.search.ui.PlaceSearchActions
import com.mobile.skwirl.feature.weather.search.ui.PlaceSearchScreen
import com.mobile.skwirl.feature.weather.search.ui.SEARCH_FIELD_TAG
import com.mobile.skwirl.feature.weather.search.ui.SearchSamples
import com.mobile.skwirl.feature.weather.search.ui.answers
import com.mobile.skwirl.feature.weather.search.ui.isPoliteLiveRegion
import com.mobile.skwirl.feature.weather.search.ui.settle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

private val Permissions = listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)

/**
 * "Use my location" on screen: every state, and the real screen → permission dialog → view model → library path with the
 * system dialog and the location faked.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CurrentLocationUiTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val presentation = StandardTestDispatcher()
    private val harness = LocationHarness()
    private val dialog = FakePermissionDialog()
    private val search =
        PlaceSearchHarness(presentation, handler = { answers("Spl" to listOf(SearchSamples.split)).invoke(it.query) })
    private val chosen = mutableListOf<Place>()
    private var open by mutableStateOf(true)

    @Before
    fun noPermission() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).denyPermissions(*Permissions.toTypedArray())
        explain(false)
    }

    private fun explain(rationale: Boolean) {
        val packages = shadowOf(RuntimeEnvironment.getApplication().packageManager)
        Permissions.forEach { packages.setShouldShowRequestPermissionRationale(it, rationale) }
    }

    private fun grantApproximate() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    /** What the system dialog answers when the user picks "Approximate". */
    private fun answerApproximate() {
        grantApproximate()
        dialog.answer(mapOf(Permissions[0] to true, Permissions[1] to false))
        rule.settle(presentation)
    }

    private fun answerDeny() {
        dialog.answer(Permissions.associateWith { false })
        rule.settle(presentation)
    }

    /** Search wired to the same library the location uses, as in the app. */
    private fun showSearch(): CurrentLocationViewModel {
        val location = harness.viewModel()
        val library = harness.library
        val recents =
            object : RecentSearches {
                override val recentPlaces = library.recent

                override suspend fun record(place: Place) = library.choose(place)

                override suspend fun clear() = library.clearRecent()
            }
        val viewModel: PlaceSearchViewModel = search.viewModel(recents = recents)
        rule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides dialog) {
                SkwirlTheme(reduceMotion = true) {
                    if (open) {
                        PlaceSearchScreen(
                            onSelectPlace = {
                                chosen += it
                                open = false
                            },
                            onBack = { open = false },
                            viewModel = viewModel,
                            locationViewModel = location,
                        )
                    }
                }
            }
        }
        rule.settle(presentation)
        return location
    }

    private fun entry() = rule.onNodeWithTag(LOCATION_ENTRY_TAG)

    private fun tapEntry() {
        entry().performClick()
        rule.settle(presentation)
    }

    private fun status() = rule.onNodeWithTag(LOCATION_STATUS_TAG)

    private fun action(description: String) = rule.onNode(hasContentDescription(description) and hasClickAction())

    @Test
    fun nothingIsAskedBeforeTheTapAndTheTapAsksForApproximateAndPrecise() {
        showSearch()
        entry().assertMinTouchTarget()
        assertEquals(0, dialog.requests)

        tapEntry()

        assertEquals(1, dialog.requests)
        assertEquals(Permissions, dialog.requested)
        assertEquals(0, harness.provider.calls)
    }

    @Test
    fun approximateLocationSelectsThePlaceAndClosesSearch() {
        harness.provider.immediate = Fix
        showSearch()
        tapEntry()

        answerApproximate()

        assertEquals(
            "Zagreb",
            harness.library.selected.value
                ?.name,
        )
        assertEquals(listOf("Zagreb"), chosen.map { it.name })
        assertEquals(false, open)
    }

    @Test
    fun aDenialLeavesSearchUsableAndIsNotAskedAgain() {
        showSearch()
        tapEntry()
        explain(true)

        answerDeny()

        status().assertContentDescriptionEquals("Location wasn’t allowed. You can still search for a place.")
        status().assert(isPoliteLiveRegion)
        assertEquals(1, dialog.requests)

        rule.onNodeWithTag(SEARCH_FIELD_TAG).performTextReplacement("Spl")
        rule.settle(presentation)
        rule.onNode(hasContentDescription("Split, Split-Dalmatia, Croatia") and hasClickAction()).performClick()
        rule.settle(presentation)
        assertEquals(listOf("Split"), chosen.map { it.name })
        assertEquals(1, dialog.requests)
    }

    @Test
    fun theRationaleComesBeforeAskingAgain() {
        explain(true)
        showSearch()

        tapEntry()
        status().assert(isPoliteLiveRegion)
        status().assert(hasContentDescription("Approximate is enough", substring = true))
        assertEquals(0, dialog.requests)

        action("Continue to the location permission").assertMinTouchTarget().performClick()
        rule.settle(presentation)
        assertEquals(1, dialog.requests)
    }

    @Test
    fun notNowClosesTheRationaleWithoutAsking() {
        explain(true)
        showSearch()
        tapEntry()

        action("Not now").performClick()
        rule.settle(presentation)

        status().assertContentDescriptionEquals("")
        assertEquals(0, dialog.requests)
    }

    @Test
    fun aPermanentDenialOffersTheAppSettings() {
        showSearch()
        tapEntry()

        answerDeny()
        status().assertContentDescriptionEquals("Location is off for Skwirl. Allow it in settings, or search for a place.")
        action("Open settings for Skwirl").assertMinTouchTarget().performClick()

        val intent = shadowOf(rule.activity).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:${rule.activity.packageName}", intent.dataString)
    }

    @Test
    fun anInterruptedDialogIsNotADenial() {
        showSearch()
        tapEntry()

        dialog.answer(emptyMap())
        rule.settle(presentation)

        status().assertContentDescriptionEquals("")
    }

    @Test
    fun locationSwitchedOffOffersTheLocationSettings() {
        grantApproximate()
        harness.provider.immediate = LocationResult.Disabled
        showSearch()

        tapEntry()
        status().assertContentDescriptionEquals("Location is turned off on this device. Turn it on, or search for a place.")
        action("Open settings for device location").performClick()

        assertEquals(Settings.ACTION_LOCATION_SOURCE_SETTINGS, shadowOf(rule.activity).nextStartedActivity.action)
    }

    @Test
    fun aTimeoutAndAnUnavailableLocationOfferRetry() {
        grantApproximate()
        harness.provider.immediate = LocationResult.Timeout
        showSearch()
        tapEntry()
        status().assertContentDescriptionEquals("Couldn’t find your location in time.")

        harness.provider.immediate = LocationResult.Unavailable
        action("Retry finding your location").assertMinTouchTarget().performClick()
        rule.settle(presentation)
        status().assertContentDescriptionEquals("Your location isn’t available right now.")

        harness.provider.immediate = Fix
        action("Retry finding your location").performClick()
        rule.settle(presentation)
        assertEquals(listOf("Zagreb"), chosen.map { it.name })
        assertEquals("allowed already: never asked", 0, dialog.requests)
    }

    @Test
    fun locatingCanBeCancelled() {
        grantApproximate()
        showSearch()
        tapEntry()

        status().assertContentDescriptionEquals("Finding your location…")
        entry().assertIsNotEnabled()
        action("Cancel finding your location").performClick()
        rule.settle(presentation)

        status().assertContentDescriptionEquals("")
        assertEquals(1, harness.provider.cancellations)
    }

    @Test
    fun typingAQueryCancelsTheRequest() {
        grantApproximate()
        showSearch()
        tapEntry()

        rule.onNodeWithTag(SEARCH_FIELD_TAG).performTextReplacement("Spl")
        rule.settle(presentation)
        harness.provider.answer(Fix)
        rule.settle(presentation)

        entry().assertDoesNotExist()
        assertEquals(1, harness.provider.cancellations)
        assertEquals(null, harness.library.selected.value)
        assertEquals(true, open)
    }

    @Test
    fun aPlacePickedWhileLocatingIsNotOverriddenByTheLateFix() {
        grantApproximate()
        runBlocking { harness.library.choose(SearchSamples.rijeka) }
        showSearch()
        tapEntry()

        rule.onNode(hasContentDescription("Rijeka", substring = true) and hasClickAction()).performClick()
        rule.settle(presentation)
        harness.provider.answer(Fix)
        rule.settle(presentation)

        assertEquals(
            "Rijeka",
            harness.library.selected.value
                ?.name,
        )
        assertEquals(listOf("Rijeka"), chosen.map { it.name })
    }

    @Test
    fun leavingSearchStopsTheRequest() {
        grantApproximate()
        showSearch()
        tapEntry()

        rule.onNodeWithContentDescription("Back").performClick()
        rule.settle(presentation)

        assertEquals(1, harness.provider.cancellations)
        assertEquals(null, harness.library.selected.value)
    }

    @Test
    fun everyStateKeepsOneEntryAboveTheSearchResultsStates() {
        var state by mutableStateOf(CurrentLocationState.IDLE)
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                PlaceSearch(
                    state = SearchSamples.recent,
                    query = rememberTextFieldState(),
                    actions = PlaceSearchActions({}, {}, {}, {}),
                    focusField = false,
                    location = CurrentLocationControls(state, {}, {}, {}, {}, {}),
                )
            }
        }
        CurrentLocationState.entries.forEach {
            state = it
            rule.waitForIdle()
            rule.onAllNodes(hasClickAction() and hasText("Use my location")).assertCountEquals(1)
            // The same node in every state, so each change of its description is announced.
            status().assert(isPoliteLiveRegion)
            if (it == CurrentLocationState.IDLE) status().assertContentDescriptionEquals("")
        }
    }

    @Test
    fun theWelcomeBlockOffersMyLocationUnderSearch() {
        harness.provider.immediate = Fix
        val location = harness.viewModel()
        val dashboard = DashboardHarness(presentation)
        val viewModel = dashboard.viewModel(defaultPlace = DefaultPlaceProvider { null })
        rule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides dialog) {
                SkwirlTheme(reduceMotion = true) {
                    WeatherHomeScreen(onSearch = {}, viewModel = viewModel, welcomeLocation = { WelcomeLocation(location) })
                }
            }
        }
        rule.settle(presentation)
        rule.onNodeWithText("Search for a place").assertExists()
        assertEquals(0, dialog.requests)

        entry().assertMinTouchTarget()
        tapEntry()
        answerApproximate()

        assertEquals(
            "Zagreb",
            harness.library.selected.value
                ?.name,
        )
    }

    private fun SemanticsNodeInteraction.assertMinTouchTarget(): SemanticsNodeInteraction {
        val node = fetchSemanticsNode()
        with(node.layoutInfo.density) {
            val bounds = node.touchBoundsInRoot
            assertTrue("touch height ${bounds.height.toDp()}", bounds.height.toDp() >= 48.dp)
            assertTrue("touch width ${bounds.width.toDp()}", bounds.width.toDp() >= 48.dp)
        }
        return this
    }
}
