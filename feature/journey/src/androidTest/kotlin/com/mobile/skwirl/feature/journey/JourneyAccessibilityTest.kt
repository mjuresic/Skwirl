package com.mobile.skwirl.feature.journey

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.feature.journey.planner.InputIssue
import com.mobile.skwirl.feature.journey.planner.InputProblem
import com.mobile.skwirl.feature.journey.planner.InputTarget
import com.mobile.skwirl.feature.journey.planner.JourneyDraft
import com.mobile.skwirl.feature.journey.planner.JourneyPlacePicker
import com.mobile.skwirl.feature.journey.planner.JourneySearchState
import com.mobile.skwirl.feature.journey.planner.PickerActions
import com.mobile.skwirl.feature.journey.planner.PlaceSlot
import com.mobile.skwirl.feature.journey.planner.SearchStatus
import com.mobile.skwirl.feature.journey.planner.StopDraft
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 34)
class JourneyAccessibilityTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun planValidationFocusesTheMissingOriginInKeyboardMode() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.setInTouchMode(false)
        try {
            showMissingOriginForm()
            click(R.string.journey_plan)
            rule.onNodeWithText(originLabel()).assertIsFocused().assertIsDisplayed()
            assertValidationAnnouncement()
        } finally {
            instrumentation.resetInTouchMode()
        }
    }

    @Test
    fun planValidationRevealsAndAnnouncesTheMissingOriginInTouchMode() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.setInTouchMode(true)
        try {
            showMissingOriginForm()
            click(R.string.journey_plan)
            rule.onNodeWithText(originLabel()).assertIsDisplayed()
            assertValidationAnnouncement()
        } finally {
            instrumentation.resetInTouchMode()
        }
    }

    private fun showMissingOriginForm() {
        enableChecks()
        var state by mutableStateOf(JourneyUiState())
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                JourneyPlanner(
                    state = state,
                    actions =
                        JourneyActions(plan = {
                            state =
                                state.copy(
                                    validation =
                                        ValidationFeedback(
                                            InputIssue(InputTarget.PlaceField(PlaceSlot.Origin), InputProblem.MISSING_PLACE),
                                            attempt = 1,
                                        ),
                                )
                        }),
                )
            }
        }
    }

    private fun originLabel(): String =
        text(R.string.journey_place_field, text(R.string.journey_origin), text(R.string.journey_choose_place))

    private fun assertValidationAnnouncement() {
        rule
            .onNodeWithText(text(R.string.journey_missing_place))
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun reorderingAndRemovingStopsUseNamedButtons() {
        enableChecks()
        var draft by mutableStateOf(JourneyDraft(stops = listOf(StopDraft(10, north), StopDraft(20, south))))
        rule.setContent {
            SkwirlTheme(darkTheme = true, reduceMotion = true) {
                JourneyPlanner(
                    state = JourneyUiState(draft),
                    actions =
                        JourneyActions(
                            moveStop = { _, _ -> draft = draft.copy(stops = draft.stops.reversed()) },
                            removeStop = { id -> draft = draft.copy(stops = draft.stops.filterNot { it.id == id }) },
                        ),
                )
            }
        }
        click(R.string.journey_move_down, 1)
        val reordered = text(R.string.journey_place_field, text(R.string.journey_stop, 1), resultLabel(south))
        rule.onNodeWithText(reordered).performScrollTo().assertIsDisplayed()
        click(R.string.journey_remove_stop, 1)
        rule.runOnIdle { assertEquals(listOf(north), draft.stops.map { it.place }) }
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun matchesWithTheSameNameHaveDistinctAccessibleLabels() {
        enableChecks()
        var selected: Place? = null
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                JourneyPlacePicker(
                    state = JourneySearchState(PlaceSlot.Destination, "Example", SearchStatus.Matches(listOf(north, south))),
                    fieldLabel = text(R.string.journey_destination),
                    actions = PickerActions(select = { selected = it }),
                )
            }
        }
        rule.onNodeWithText(resultLabel(north)).performScrollTo().assertIsEnabled()
        rule
            .onNodeWithText(resultLabel(south))
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        rule.runOnIdle { assertEquals(south, selected) }
    }

    @Test
    fun identicalPlaceLabelsExposeDistinctResultsAndSelectTheExactPlace() {
        enableChecks()
        val alternative = south.copy(region = north.region)
        var selected: Place? = null
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                JourneyPlacePicker(
                    state = JourneySearchState(PlaceSlot.Destination, "Example", SearchStatus.Matches(listOf(alternative, north))),
                    fieldLabel = text(R.string.journey_destination),
                    actions = PickerActions(select = { selected = it }),
                )
            }
        }
        click(R.string.journey_place_alternative, resultLabel(north), 2)
        rule.runOnIdle { assertEquals(alternative, selected) }
    }

    private fun enableChecks() {
        rule.enableAccessibilityChecks(
            AccessibilityValidator()
                .setRunChecksFromRootView(true)
                .setThrowExceptionFor(AccessibilityCheckResultType.WARNING),
        )
    }

    private fun click(
        @StringRes label: Int,
        vararg arguments: Any,
    ) = rule
        .onNodeWithText(text(label, *arguments))
        .performScrollTo()
        .assertIsEnabled()
        .performClick()

    private fun resultLabel(place: Place): String = text(R.string.journey_place_details, place.name, requireNotNull(place.region))

    private fun text(
        @StringRes id: Int,
        vararg arguments: Any,
    ): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *arguments)

    private val north = Place("Example", ZoneOffset.UTC, Coordinates.of(0.0, 0.0), region = "North")
    private val south = Place("Example", ZoneOffset.UTC, Coordinates.of(0.0, 1.0), region = "South")
}
