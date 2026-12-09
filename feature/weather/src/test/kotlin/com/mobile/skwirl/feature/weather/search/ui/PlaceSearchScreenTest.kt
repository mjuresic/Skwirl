package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.location.LocationHarness
import com.mobile.skwirl.feature.weather.search.PlaceSearchHarness
import com.mobile.skwirl.feature.weather.search.PlaceSearchViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val KRK_TOWN = "Krk, Primorje-Gorski Kotar, Croatia"
private const val KRK_ISLAND = "Krk, Primorje-Gorski Kotar, Island of Krk, Croatia"
private const val KRKA = "Krka, Šibenik-Knin, Croatia"
private const val SPLIT = "Split, Split-Dalmatia, Croatia"

/** City search on the JVM with the real view model and a fake repository (SCREENS.md §2, W-011 acceptance). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PlaceSearchScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val presentation = StandardTestDispatcher()
    private var respond: (String) -> SearchResponse =
        answers(
            "Krk" to listOf(SearchSamples.krkTown, SearchSamples.krkIsland, SearchSamples.krka),
            "Krka" to listOf(SearchSamples.krka),
            "Spl" to listOf(SearchSamples.split),
        )
    private val harness = PlaceSearchHarness(presentation, handler = { respond(it.query) })
    private val location = LocationHarness().viewModel()
    private val chosen = mutableListOf<Place>()
    private var backs = 0

    private fun show(
        viewModel: PlaceSearchViewModel = harness.viewModel(),
        fontScale: Float = 1f,
    ): PlaceSearchViewModel {
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                SkwirlTheme(darkTheme = false, reduceMotion = true) {
                    PlaceSearchScreen(
                        onSelectPlace = { chosen += it },
                        onBack = { backs++ },
                        viewModel = viewModel,
                        locationViewModel = location,
                    )
                }
            }
        }
        rule.settle(presentation)
        return viewModel
    }

    private fun field() = rule.onNodeWithTag(SEARCH_FIELD_TAG)

    private fun status() = rule.onNodeWithTag(SEARCH_STATUS_TAG)

    private fun type(text: String) {
        field().performTextReplacement(text)
        rule.settle(presentation)
    }

    private fun row(description: String) = rule.onNode(hasContentDescription(description) and hasClickAction())

    private fun SemanticsNodeInteraction.assertMinTouchTarget(): SemanticsNodeInteraction {
        val node = fetchSemanticsNode()
        with(node.layoutInfo.density) {
            val bounds = node.touchBoundsInRoot
            assertTrue("touch height ${bounds.height.toDp()}", bounds.height.toDp() >= 48.dp)
            assertTrue("touch width ${bounds.width.toDp()}", bounds.width.toDp() >= 48.dp)
        }
        return this
    }

    private fun record(vararg places: Place) = runBlocking { places.forEach { harness.recentSearches.record(it) } }

    @Test
    fun fieldIsFocusedOnOpenAndLabelledAsSearch() {
        show()

        field().assertIsFocused().assert(hasHint("Search for a place"))
        rule.onNodeWithText("Search for a town or city").assert(isHeading)
        rule.onNodeWithContentDescription("Back").assert(hasClickAction()).assertMinTouchTarget()
    }

    @Test
    fun typingShowsDisambiguatedResultsAsSingleButtonNodes() {
        show()

        type("Krk")

        status().assertTextEquals("3 results")
        listOf(KRK_TOWN, KRK_ISLAND, KRKA).forEach { row(it).assertIsEnabled().assertMinTouchTarget() }
        rule.onNodeWithText("Primorje-Gorski Kotar · Croatia", useUnmergedTree = true).assertExists()
        assertEquals(listOf("Krk"), harness.repository.requests.map { it.query })
    }

    @Test
    fun selectingAResultReportsExactlyThatPlace() {
        show()
        type("Krk")

        row(KRKA).performClick()
        rule.waitForIdle()

        assertEquals(listOf(SearchSamples.krka), chosen)
    }

    @Test
    fun imeSearchNeverChoosesAPlace() {
        show()
        type("Krk")

        field().performImeAction()
        rule.waitForIdle()

        assertTrue(chosen.isEmpty())
        row(KRK_TOWN).assertExists()
    }

    @Test
    fun previousResultsStayDimmedAndUnselectableUntilReplacedAndAreNeverMixedIn() {
        show()
        type("Krk")

        field().performTextReplacement("Krka")
        rule.typeWithoutSettling(presentation)

        status().assertTextEquals("Updating results for “Krka”…").assert(isNotLiveRegion)
        rule.onNodeWithTag(SEARCH_PROGRESS_TAG, useUnmergedTree = true).assertExists()
        listOf(KRK_TOWN, KRK_ISLAND, KRKA).forEach { rule.onNodeWithContentDescription(it).assertIsNotEnabled() }

        rule.settle(presentation)

        status().assertTextEquals("1 result")
        row(KRKA).assertIsEnabled()
        rule.onAllNodesWithContentDescription(KRK_TOWN).assertCountEquals(0)
        rule.onAllNodesWithContentDescription(KRK_ISLAND).assertCountEquals(0)
        rule.onNodeWithTag(SEARCH_PROGRESS_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun noMatchExplainsWhatToDo() {
        show()

        type("Krzz")

        // One heading node, announced once: the status item is the whole message.
        status()
            .assert(isHeading)
            .assert(isPoliteLiveRegion)
            .assertContentDescriptionEquals("No places found for “Krzz”. Check the spelling or try a nearby town.")
        rule.onNodeWithText("No places found for “Krzz”", useUnmergedTree = true).assertExists()
    }

    @Test
    fun failureKeepsTheQueryAndRetrySearchesAgain() {
        respond = { DomainResult.Failure(WeatherError.Http(503)) }
        show()
        type("Krk")

        status()
            .assert(isHeading)
            .assert(isPoliteLiveRegion)
            .assertContentDescriptionEquals("Search didn’t work. The place search is having problems. Try again in a few minutes.")
        field().assertTextEquals("Krk", includeEditableText = true)

        respond = answers("Krk" to listOf(SearchSamples.krkTown))
        rule
            .onNodeWithContentDescription("Retry search")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertMinTouchTarget()
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.settle(presentation)

        row(KRK_TOWN).assertExists()
        assertEquals(2, harness.repository.requests.size)
    }

    @Test
    fun rateLimitedSaysSo() {
        respond = { DomainResult.Failure(WeatherError.RateLimited()) }
        show()
        type("Krk")

        status().assertContentDescriptionEquals("Too many searches. Try again shortly.")
        rule.onNodeWithText("Too many searches", useUnmergedTree = true).assertExists()
        rule.onNodeWithContentDescription("Retry search").assertExists()
    }

    @Test
    fun offlineOffersRetryAndKeepsRecentPlacesSelectable() {
        record(SearchSamples.split)
        respond = { DomainResult.Failure(WeatherError.Network(NetworkFailureKind.OFFLINE)) }
        show()
        type("Krk")

        status().assert(isHeading).assertContentDescriptionEquals("You’re offline. Search needs a connection.")
        rule.onNodeWithContentDescription("Retry search").assertExists()
        rule.onNodeWithText("Recent").assert(isHeading)

        row(SPLIT).performClick()
        rule.waitForIdle()

        assertEquals(listOf(SearchSamples.split), chosen)
    }

    @Test
    fun offlineRetrySitsRightUnderTheMessageAboveSavedAndRecent() {
        record(SearchSamples.split)
        harness.recentSearches.saved.value = listOf(SearchSamples.rijeka)
        respond = { DomainResult.Failure(WeatherError.Network(NetworkFailureKind.OFFLINE)) }
        show()
        type("Krk")

        val top = { node: SemanticsNodeInteraction -> node.fetchSemanticsNode().boundsInRoot.top }
        val order =
            listOf(
                status(),
                rule.onNodeWithContentDescription("Retry search"),
                rule.onNode(hasText("Saved") and isHeading),
                rule.onNode(hasText("Recent") and isHeading),
            ).map(top)
        assertEquals(order.sorted(), order)
    }

    @Test
    fun recentSearchesShowAndClearingAsksFirst() {
        record(SearchSamples.rijeka, SearchSamples.split)
        show()

        rule.onNodeWithText("Recent").assert(isHeading)
        // One spoken label per row: the visible name and region are not merged in a second time.
        row(SPLIT).assertExists().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
        val clear = rule.onNodeWithContentDescription("Clear recent searches")
        clear
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertMinTouchTarget()
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.onNode(hasText("Clear recent searches?") and hasAnyAncestor(isDialog())).assertExists()
        rule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        rule.waitForIdle()
        row(SPLIT).assertExists()

        clear.performSemanticsAction(SemanticsActions.OnClick)
        rule.onNode(hasText("Clear") and hasAnyAncestor(isDialog())).performClick()
        rule.settle(presentation)

        rule.onAllNodesWithContentDescription(SPLIT).assertCountEquals(0)
        rule.onNodeWithText("Search for a town or city").assertExists()
    }

    @Test
    fun theResultCountIsAnnouncedOncePerSettledSetNotPerKeystroke() {
        show()

        // Typing: the status line exists but is not a live region, so nothing is spoken per keystroke.
        listOf("K", "Kr", "Krk").forEach { text ->
            field().performTextReplacement(text)
            rule.typeWithoutSettling(presentation)
            if (text.length >= 2) status().assertTextEquals("Searching…").assert(isNotLiveRegion)
        }
        val statusNode = status().fetchSemanticsNode().id

        rule.settle(presentation)

        // The same node changes its text and becomes a polite live region: one announcement.
        assertEquals(statusNode, status().fetchSemanticsNode().id)
        status().assert(isPoliteLiveRegion).assertContentDescriptionEquals("3 places found for “Krk”")
        assertEquals("only the settled query is searched", listOf("Krk"), harness.repository.requests.map { it.query })

        // The next query is announced once more when it settles, even with the same count.
        type("Krka")
        status().assert(isPoliteLiveRegion).assertContentDescriptionEquals("1 place found for “Krka”")
    }

    @Test
    fun clearSearchEmptiesTheFieldAndKeepsFocusThere() {
        show()
        type("Krk")

        rule.onNodeWithContentDescription("Clear search").assertMinTouchTarget().performClick()
        rule.settle(presentation)

        field().assertTextEquals("", includeEditableText = true).assertIsFocused()
        rule.onNodeWithContentDescription("Clear search").assertDoesNotExist()
        rule.onNodeWithText("Search for a town or city").assertExists()
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun worksWithAHardwareKeyboardOnly() {
        lateinit var inputMode: InputModeManager
        val viewModel = harness.viewModel()
        rule.setContent {
            inputMode = LocalInputModeManager.current
            SkwirlTheme(reduceMotion = true) {
                PlaceSearchScreen(
                    onSelectPlace = { chosen += it },
                    onBack = { backs++ },
                    viewModel = viewModel,
                    locationViewModel = location,
                )
            }
        }
        rule.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        rule.settle(presentation)
        field().assertIsFocused()
        type("Krk")

        rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        rule.onNodeWithContentDescription(KRK_TOWN).assertIsFocused()
        rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        rule.onNodeWithContentDescription(KRK_ISLAND).assertIsFocused()
        rule.onRoot().performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
        assertEquals(listOf(SearchSamples.krkIsland), chosen)

        // Escape clears the query first and keeps the field focused, then closes search.
        rule.onRoot().performKeyInput { pressKey(Key.Escape) }
        rule.settle(presentation)
        field().assertTextEquals("", includeEditableText = true).assertIsFocused()
        assertEquals(0, backs)
        rule.onRoot().performKeyInput { pressKey(Key.Escape) }
        rule.waitForIdle()
        assertEquals(1, backs)
    }

    @Test
    fun theBackButtonClosesWithoutChoosing() {
        show()
        type("Krk")

        rule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, backs)
        assertTrue(chosen.isEmpty())
    }

    @Test
    fun namesAndRegionsWrapAt200PercentFontInsteadOfBeingCut() {
        show(fontScale = 2f)
        type("Krk")

        listOf("Krk", "Primorje-Gorski Kotar, Island of Krk · Croatia").forEach { text ->
            val layouts = mutableListOf<TextLayoutResult>()
            rule
                .onNode(hasText(text) and hasAnyAncestor(hasContentDescription(KRK_ISLAND)), useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            assertFalse("$text exceeds its lines", layout.multiParagraph.didExceedMaxLines)
            assertFalse("$text is ellipsized", (0 until layout.lineCount).any(layout::isLineEllipsized))
        }
        row(KRK_ISLAND).assertMinTouchTarget()
    }

    @Test
    fun croatianInputIsSentAsTyped() {
        respond = answers("Čakovec" to listOf(SearchSamples.cakovec))
        show()

        type("Čakovec")

        row("Čakovec, Međimurje, Croatia").assertExists()
        assertEquals(
            "Čakovec",
            harness.repository.requests
                .single()
                .query,
        )
        assertTrue(
            field()
                .fetchSemanticsNode()
                .config
                .contains(SemanticsProperties.EditableText),
        )
    }

    @Test
    fun aStaleRowTappedInTheFrameOfAnEditSelectsNothingAndRecordsNoRecent() {
        show()
        type("Krk")
        val click = checkNotNull(row(KRKA).fetchSemanticsNode().config[SemanticsActions.OnClick].action)

        // The edit and the tap land before the view model or the screen has seen the new text.
        rule.runOnUiThread {
            rule.onNodeWithTag(SEARCH_FIELD_TAG).fetchSemanticsNode().config[SemanticsActions.SetText].action?.invoke(
                androidx.compose.ui.text
                    .AnnotatedString("Krka"),
            )
            click()
        }
        rule.settle(presentation)

        assertTrue("no navigation", chosen.isEmpty())
        val recents = runBlocking { harness.recentSearches.recentPlaces.first() }
        assertTrue("no recent recorded: $recents", recents.isEmpty())
    }
}
