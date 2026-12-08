package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.WeatherHomeScreen
import com.mobile.skwirl.feature.weather.dashboard.DashboardHarness
import com.mobile.skwirl.feature.weather.dashboard.DefaultPlaceProvider
import com.mobile.skwirl.feature.weather.dashboard.WeatherDashboardViewModel
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import com.mobile.skwirl.feature.weather.dashboard.Zagreb
import com.mobile.skwirl.feature.weather.dashboard.savedPlace
import com.mobile.skwirl.feature.weather.location.LocationHarness
import com.mobile.skwirl.feature.weather.search.PlaceSearchHarness
import com.mobile.skwirl.feature.weather.search.PlaceSearchViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The whole place change with fakes and the real view models: Weather home → place selector → search → type → pick →
 * the dashboard shows exactly that place. The host stands in for navigation the way `:app` wires it: search delivers
 * the committed selection through the observed source and closes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WeatherSearchFlowTest {
    @get:Rule
    val rule = createComposeRule()

    private val presentation = StandardTestDispatcher()
    private val dashboard = DashboardHarness(presentation)
    private val respond = answers("Spl" to listOf(SearchSamples.split), "Krk" to listOf(SearchSamples.krkTown, SearchSamples.krkIsland))
    private val search = PlaceSearchHarness(presentation, handler = { respond(it.query) })
    private var searching by mutableStateOf(false)
    private val location = LocationHarness().viewModel()
    private val dashboardState = SavedStateHandle()

    private fun show(): Pair<WeatherDashboardViewModel, PlaceSearchViewModel> {
        val source =
            object : DefaultPlaceProvider {
                override val selections =
                    search.recentSearches.recentPlaces.map {
                        it.firstOrNull()
                            ?: Zagreb
                    }

                override suspend fun defaultPlace() = selections.first()
            }
        val dashboardViewModel = dashboard.viewModel(savedState = dashboardState, defaultPlace = source)
        val searchViewModel = search.viewModel()
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                if (searching) {
                    PlaceSearchScreen(
                        onSelectPlace = {
                            searching = false
                        },
                        onBack = { searching = false },
                        viewModel = searchViewModel,
                        locationViewModel = location,
                    )
                } else {
                    WeatherHomeScreen(onSearch = { searching = true }, viewModel = dashboardViewModel)
                }
            }
        }
        rule.settle(presentation)
        return dashboardViewModel to searchViewModel
    }

    private fun shownPlace(viewModel: WeatherDashboardViewModel): String? =
        when (val state = viewModel.uiState.value) {
            is WeatherUiState.Loading -> state.place?.name
            is WeatherUiState.Content -> state.place.name
            is WeatherUiState.Error -> state.place.name
            WeatherUiState.NoPlace -> null
        }

    @Test
    fun choosingAResultShowsExactlyThatPlaceOnTheDashboard() {
        val (dashboardViewModel, _) = show()
        assertEquals("Zagreb", shownPlace(dashboardViewModel))

        rule.onNode(hasContentDescription("Zagreb, change place") and hasClickAction()).performClick()
        rule.settle(presentation)
        rule.onNodeWithTag(SEARCH_FIELD_TAG).performTextReplacement("Spl")
        rule.settle(presentation)
        rule.onNode(hasContentDescription("Split, Split-Dalmatia, Croatia") and hasClickAction()).performClick()
        rule.settle(presentation)

        assertEquals(false, searching)
        assertEquals("Split", shownPlace(dashboardViewModel))
        rule.onNode(hasContentDescription("Split, change place") and hasClickAction()).assertExists()
        assertEquals("the exact place is selected", SearchSamples.split, dashboardState.savedPlace())
    }

    @Test
    fun ofTwoSameNamedResultsTheOneTappedIsShown() {
        val (dashboardViewModel, _) = show()
        rule.onNode(hasContentDescription("Zagreb, change place") and hasClickAction()).performClick()
        rule.settle(presentation)
        rule.onNodeWithTag(SEARCH_FIELD_TAG).performTextReplacement("Krk")
        rule.settle(presentation)

        rule.onNode(hasContentDescription("Krk, Primorje-Gorski Kotar, Island of Krk, Croatia") and hasClickAction()).performClick()
        rule.settle(presentation)

        val state = dashboardViewModel.uiState.value as WeatherUiState.Loading
        assertEquals("Krk", state.place?.name)
        assertEquals(SearchSamples.krkIsland, dashboardState.savedPlace())
    }

    @Test
    fun backFromSearchKeepsThePreviousPlace() {
        val (dashboardViewModel, _) = show()
        rule.onNode(hasContentDescription("Zagreb, change place") and hasClickAction()).performClick()
        rule.settle(presentation)
        rule.onNodeWithTag(SEARCH_FIELD_TAG).performTextReplacement("Spl")
        rule.settle(presentation)

        rule.onNodeWithContentDescription("Back").performClick()
        rule.settle(presentation)

        assertEquals(false, searching)
        assertEquals("Zagreb", shownPlace(dashboardViewModel))
        rule.onNode(hasContentDescription("Zagreb, change place") and hasClickAction()).assertExists()
    }
}
