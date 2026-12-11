package com.mobile.skwirl.feature.weather.places

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.feature.weather.dashboard.Retrieved
import com.mobile.skwirl.feature.weather.dashboard.Zagreb
import com.mobile.skwirl.feature.weather.dashboard.forecast
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.ZoneId
import java.util.Locale

private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

/** Saved places on the JVM: spoken rows, actions, states, focus and announcements (SCREENS.md §3). */
@RunWith(RobolectricTestRunner::class)
class SavedPlacesUiTest {
    @get:Rule
    val rule = createComposeRule()

    private val split =
        Place("Split", ZoneId.of("Europe/Zagreb"), Coordinates.of(43.508, 16.44), "Split-Dalmatia", "Croatia")
    private val krk = Place("Krk", ZoneId.of("Europe/Zagreb"), Coordinates.of(45.027, 14.575), null, "Croatia")
    private val events = mutableListOf<String>()

    /** What a move answers, once [moveGate] (when set) lets it finish. */
    private var moveStored = true
    private var moveGate: CompletableDeferred<Unit>? = null

    private val actions =
        SavedPlacesActions(
            select = { events += "select ${it.name}" },
            search = { events += "search" },
            move = { row, up ->
                events += "move ${row.name} ${if (up) "up" else "down"}"
                moveGate?.await()
                moveStored
            },
            remove = { events += "remove ${it.name}" },
            retry = { events += "retry" },
            close = { events += "close" },
        )

    private fun rows(now: java.time.Instant = Retrieved.plus(Duration.ofHours(3))) =
        savedRows(
            places = listOf(split, Zagreb, krk),
            selected = Zagreb,
            forecasts = listOf(forecast(split, retrievedAt = Retrieved), forecast(Zagreb, retrievedAt = Retrieved), null),
            now = now,
            locale = Locale.UK,
        )

    private fun show(
        state: SavedPlacesUi,
        offline: Boolean = false,
        fontScale: Float = 1f,
        dark: Boolean = false,
    ) {
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                SkwirlTheme(darkTheme = dark, reduceMotion = true) {
                    SavedPlacesList(state = state, offline = offline, title = "Saved places", actions = actions)
                }
            }
        }
    }

    private fun row(key: String): SemanticsNodeInteraction = rule.onNodeWithTag(SAVED_ROW_TAG + key)

    private fun SemanticsNodeInteraction.customActionLabels(): List<String> =
        fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.CustomActions)
            .orEmpty()
            .map { it.label }

    private fun SemanticsNodeInteraction.invokeCustomAction(label: String) {
        val action =
            fetchSemanticsNode()
                .config
                .getOrNull(SemanticsActions.CustomActions)
                .orEmpty()
                .first { it.label == label }
        rule.runOnIdle { action.action() }
    }

    @Test
    fun rowIsOneNodeWithTheSpokenSummaryAndRelativeAge() {
        val rows = rows()
        show(SavedPlacesUi.Content(rows))

        row(rows[1].key).assertContentDescriptionEquals(
            "Zagreb, Croatia. Local time 17:00. Forecast: Overcast, 20 degrees Celsius, high 21, low 12. Retrieved 3 hours ago.",
        )
        row(rows[0].key).assertContentDescriptionEquals(
            "Split, Split-Dalmatia, Croatia. Local time 17:00. Forecast: Overcast, 20 degrees Celsius, high 21, low 12. " +
                "Retrieved 3 hours ago.",
        )
        // Visible: one compact line and the relative age, never a numeric date. Non-breaking spaces keep each separator
        // with the part it ends and "Max 21° Min 12°" on one line.
        val line = "17:00\u00A0· Overcast\u00A0· Max\u00A021°\u00A0Min\u00A012°"
        assertEquals(2, rule.onAllNodes(hasText(line), useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(2, rule.onAllNodes(hasText("Retrieved 3 h ago"), useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun freshRowDoesNotMentionRetrieval() {
        val rows = rows(now = Retrieved.plus(Duration.ofMinutes(5)))
        show(SavedPlacesUi.Content(rows))

        row(rows[1].key).assertContentDescriptionEquals(
            "Zagreb, Croatia. Local time 14:05. Forecast: Partly cloudy, 18 degrees Celsius, high 21, low 12.",
        )
        assertEquals(0, rule.onAllNodes(hasText("Retrieved", substring = true), useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun uncachedRowSaysNoForecastSaved() {
        val rows = rows()
        show(SavedPlacesUi.Content(rows))

        row(rows[2].key).assertContentDescriptionEquals("Krk, Croatia. No forecast saved.")
        rule.onNode(hasText("No forecast saved"), useUnmergedTree = true).assertExists()
    }

    @Test
    fun selectedStateIsExposedAndClickSelects() {
        val rows = rows()
        show(SavedPlacesUi.Content(rows))

        row(rows[1].key).assertIsSelected()
        row(rows[0].key).assertIsNotSelected().performClick()
        assertEquals(listOf("select Split"), events)
    }

    @Test
    fun customActionsMatchTheMenuAndOmitImpossibleMoves() {
        val rows = rows()
        show(SavedPlacesUi.Content(rows))

        assertEquals(listOf("Move down", "Remove"), row(rows[0].key).customActionLabels())
        assertEquals(listOf("Move up", "Move down", "Remove"), row(rows[1].key).customActionLabels())
        assertEquals(listOf("Move up", "Remove"), row(rows[2].key).customActionLabels())

        rule.onNodeWithContentDescription("Options for Krk").performClick()
        rule.onNodeWithText("Move up").assertExists()
        assertEquals(0, rule.onAllNodes(hasText("Move down")).fetchSemanticsNodes().size)
        rule.onNodeWithText("Remove").performClick()
        assertEquals(listOf("remove Krk"), events)
    }

    @Test
    fun optionsButtonHasMinimumTouchTarget() {
        show(SavedPlacesUi.Content(rows()))

        val node = rule.onNodeWithContentDescription("Options for Zagreb").fetchSemanticsNode()
        with(node.layoutInfo.density) {
            assertTrue(node.touchBoundsInRoot.width.toDp() >= 48.dp && node.touchBoundsInRoot.height.toDp() >= 48.dp)
        }
        assertTrue(node.config.contains(SemanticsActions.OnClick))
    }

    @Test
    fun moveAnnouncesAndKeepsTheRow() {
        var state by mutableStateOf<SavedPlacesUi>(SavedPlacesUi.Content(rows()))
        rule.setContent { SkwirlTheme(darkTheme = false, reduceMotion = true) { SavedPlacesList(state, false, "Saved places", actions) } }
        val zagreb = state.let { (it as SavedPlacesUi.Content).rows[1] }

        row(zagreb.key).invokeCustomAction("Move up")
        rule.waitForIdle()
        assertEquals(listOf("move Zagreb up"), events)
        rule.onNodeWithTag(PLACES_ANNOUNCEMENT_TAG).assert(hasContentDescription("Moved Zagreb up"))
        state =
            SavedPlacesUi.Content(
                savedRows(listOf(Zagreb, split, krk), Zagreb, listOf(null, null, null), Retrieved, Locale.UK),
            )
        row(zagreb.key).assertExists().assertIsSelected()
    }

    @Test
    fun headerOrderIsHeadingCloseSearchThenRows() {
        show(SavedPlacesUi.Content(rows()))

        rule.onNode(hasText("Saved places") and isHeading).assertExists()
        rule.onNodeWithContentDescription("Close saved places").performClick()
        rule.onNodeWithTag(PLACES_SEARCH_TAG).assertContentDescriptionEquals("Search for a place").performClick()
        assertEquals(listOf("close", "search"), events)
        val top = { tag: SemanticsNodeInteraction -> tag.fetchSemanticsNode().boundsInRoot.top }
        assertTrue(top(rule.onNodeWithContentDescription("Close saved places")) < top(rule.onNodeWithTag(PLACES_SEARCH_TAG)))
        assertTrue(top(rule.onNodeWithTag(PLACES_SEARCH_TAG)) < top(row(rows()[0].key)))
    }

    @Test
    fun emptyStateExplainsWithoutPointingAtTheScreen() {
        show(SavedPlacesUi.Content(emptyList()))

        rule.onNode(hasText("No saved places") and isHeading).assertExists()
        rule.onNodeWithText("Save a place from its forecast to see it here.").assertExists()
        rule.onNodeWithText("Search for a place").performClick()
        assertEquals(listOf("search"), events)
    }

    @Test
    fun offlineLineAboveRows() {
        val rows = rows()
        show(SavedPlacesUi.Content(rows), offline = true)

        val offline =
            rule
                .onNode(hasText("Offline", substring = true))
                .fetchSemanticsNode()
                .boundsInRoot.top
        assertTrue(offline < row(rows[0].key).fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun readErrorOffersRetryAndKeepsSearch() {
        show(SavedPlacesUi.ReadError)

        rule.onNodeWithText("Couldn’t read saved places").assertExists()
        rule.onNodeWithContentDescription("Retry reading saved places").performClick()
        rule.onNodeWithTag(PLACES_SEARCH_TAG).performClick()
        assertEquals(listOf("retry", "search"), events)
    }

    @Test
    fun loadingIsOneQuietNode() {
        show(SavedPlacesUi.Loading)

        rule.onNodeWithContentDescription("Loading saved places").assertExists()
    }

    @Test
    fun largeTextKeepsEveryRowReachable() {
        val rows = rows()
        show(SavedPlacesUi.Content(rows), fontScale = 2f)

        rule.onNodeWithTag(PLACES_SEARCH_TAG).assertExists()
        rule
            .onNode(
                SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex),
            ).performScrollToNode(hasContentDescription("Options for Krk"))
        rule.onNodeWithContentDescription("Options for Krk").assertExists()
    }

    @Test
    fun moveIsAnnouncedOnlyOnceStored() {
        val gate = CompletableDeferred<Unit>()
        moveGate = gate
        val rows = rows()
        show(SavedPlacesUi.Content(rows))

        row(rows[1].key).invokeCustomAction("Move up")
        rule.waitForIdle()
        assertEquals(listOf("move Zagreb up"), events)
        rule.onNodeWithTag(PLACES_ANNOUNCEMENT_TAG).assertDoesNotExist()

        gate.complete(Unit)
        rule.waitForIdle()
        rule.onNodeWithTag(PLACES_ANNOUNCEMENT_TAG).assert(hasContentDescription("Moved Zagreb up"))
    }

    @Test
    fun failedMoveIsNotAnnounced() {
        moveStored = false
        val rows = rows()
        show(SavedPlacesUi.Content(rows))

        row(rows[1].key).invokeCustomAction("Move up")
        rule.waitForIdle()
        assertEquals(listOf("move Zagreb up"), events)
        rule.onNodeWithTag(PLACES_ANNOUNCEMENT_TAG).assertDoesNotExist()
    }

    @Test
    fun unreadableForecastIsNotCalledUncached() {
        val rows =
            savedRows(listOf(krk), null, emptyList(), Retrieved, Locale.UK, forecastsReadable = false)
        show(SavedPlacesUi.Content(rows))

        row(rows[0].key).assertContentDescriptionEquals("Krk, Croatia. Forecast unavailable.")
        rule.onNode(hasText("Forecast unavailable"), useUnmergedTree = true).assertExists()
        rule.onNode(hasText("No forecast saved"), useUnmergedTree = true).assertDoesNotExist()
    }

    /** Row tops before a reorder, two frames after it, and once everything settled. */
    private fun reorderTops(reduceMotion: Boolean): Triple<List<Float>, List<Float>, List<Float>> {
        val before = savedRows(listOf(split, Zagreb, krk), null, listOf(null, null, null), Retrieved, Locale.UK)
        val after = savedRows(listOf(krk, Zagreb, split), null, listOf(null, null, null), Retrieved, Locale.UK)
        var state by mutableStateOf<SavedPlacesUi>(SavedPlacesUi.Content(before))
        rule.setContent {
            SkwirlTheme(darkTheme = false, reduceMotion = reduceMotion) { SavedPlacesList(state, false, "Saved places", actions) }
        }
        rule.waitForIdle()
        val tops = { before.map { row(it.key).fetchSemanticsNode().boundsInRoot.top } }
        val initial = tops()
        rule.mainClock.autoAdvance = false
        state = SavedPlacesUi.Content(after)
        Snapshot.sendApplyNotifications()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        val early = tops()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        return Triple(initial, early, tops())
    }

    @Test
    fun reducedMotionPutsMovedRowsInPlaceAtOnce() {
        val (initial, early, settled) = reorderTops(reduceMotion = true)
        assertTrue(initial != settled)
        assertEquals(settled, early)
    }

    @Test
    fun rowsSlideToTheirNewPlaceWithMotion() {
        val (initial, early, settled) = reorderTops(reduceMotion = false)
        assertTrue("rows should be between $initial and $settled: $early", early != settled && early != initial)
    }
}
