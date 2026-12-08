package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.location.LocationHarness
import com.mobile.skwirl.feature.weather.search.PlaceSearchHarness
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Search in the expanded list pane keeps one view model for the screen, yet every opening starts a new search. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PaneSearchTest {
    @get:Rule
    val rule = createComposeRule()

    private val presentation = StandardTestDispatcher()
    private val harness =
        PlaceSearchHarness(presentation, handler = { answers("Krk" to listOf(SearchSamples.krkTown)).invoke(it.query) })

    private val location = LocationHarness().viewModel()

    private fun field() = rule.onNodeWithTag(SEARCH_FIELD_TAG)

    @Test
    fun reopeningAfterBackOrAChoiceStartsEmptyWithSavedAndRecent() {
        runBlocking { harness.recentSearches.record(SearchSamples.split) }
        harness.recentSearches.saved.value = listOf(SearchSamples.rijeka)
        val viewModel = harness.viewModel()
        var open by mutableStateOf(true)
        var closes = 0
        rule.setContent {
            SkwirlTheme(darkTheme = false, reduceMotion = true) {
                if (open) {
                    val close = {
                        closes++
                        open = false
                    }
                    PlaceSearchScreen(
                        onSelectPlace = { close() },
                        onBack = close,
                        inPane = true,
                        viewModel = viewModel,
                        locationViewModel = location,
                    )
                }
            }
        }
        rule.settle(presentation)

        // Back after typing.
        field().performTextReplacement("Krk")
        rule.settle(presentation)
        rule.onNode(hasContentDescription("Krk, Primorje-Gorski Kotar, Croatia") and hasClickAction()).assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.settle(presentation)
        open = true
        rule.settle(presentation)
        field().assertTextEquals("")
        rule.onNode(hasText("Saved") and isHeading).assertExists()
        rule.onNode(hasText("Recent") and isHeading).assertExists()

        // A choice closes it too, and it reopens empty again.
        field().performTextReplacement("Krk")
        rule.settle(presentation)
        rule.onNode(hasContentDescription("Krk, Primorje-Gorski Kotar, Croatia") and hasClickAction()).performClick()
        rule.settle(presentation)
        assertEquals(2, closes)
        open = true
        rule.settle(presentation)
        field().assertTextEquals("")
        rule.onNode(hasText("Recent") and isHeading).assert(isHeading)
    }
}
