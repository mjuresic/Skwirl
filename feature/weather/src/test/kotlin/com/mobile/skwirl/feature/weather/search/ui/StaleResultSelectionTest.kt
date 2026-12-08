package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val KRKA = "Krka, Šibenik-Knin, Croatia"

/**
 * Results answer the text the view model has seen. When the field is ahead of it (the frame after an edit), the rows on
 * screen belong to an older query and must not be chosen (W-011 review item 3). Recent places stay selectable.
 */
@RunWith(RobolectricTestRunner::class)
class StaleResultSelectionTest {
    @get:Rule
    val rule = createComposeRule()

    private val chosen = mutableListOf<Place>()
    private val actions = PlaceSearchActions(onBack = {}, onSelect = { chosen += it }, onRetry = {}, onClearRecents = {})

    private fun show(fieldText: String): TextFieldState {
        val query = TextFieldState(fieldText)
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                PlaceSearch(state = SearchSamples.results, query = query, actions = actions, focusField = false)
            }
        }
        return query
    }

    private fun row() = rule.onNode(hasContentDescription(KRKA) and hasClickAction())

    @Test
    fun resultsForTheTextOnScreenCanBeChosen() {
        show("Krk")

        row().assertIsEnabled()
        rule.runOnUiThread { checkNotNull(row().fetchSemanticsNode().config[SemanticsActions.OnClick].action).invoke() }

        assertEquals(listOf(SearchSamples.krka), chosen)
    }

    @Test
    fun resultsOfAnOlderQueryAreNotSelectableWhileTheFieldIsAhead() {
        show("Krka")

        row().assertIsNotEnabled()
        assertTrue(chosen.isEmpty())
    }

    @Test
    fun aTapInTheSameFrameAsTheEditIsIgnored() {
        val query = show("Krk")
        val click = checkNotNull(row().fetchSemanticsNode().config[SemanticsActions.OnClick].action)

        // The edit and the tap land before any recomposition: the row on screen still looks selectable.
        rule.runOnUiThread {
            query.setTextAndPlaceCursorAtEnd("Krka")
            click()
        }

        assertTrue("a result of “Krk” must not be chosen for “Krka”", chosen.isEmpty())
    }

    @Test
    fun recentPlacesStaySelectableWhateverTheField() {
        val query = TextFieldState("K")
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                PlaceSearch(state = SearchSamples.recent, query = query, actions = actions, focusField = false)
            }
        }

        rule.onNode(hasContentDescription("Split, Split-Dalmatia, Croatia") and hasClickAction()).assertIsEnabled()
    }
}
