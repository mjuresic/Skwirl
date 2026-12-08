package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.search.PlaceSearchViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher

internal val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
internal val isPoliteLiveRegion = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
internal val isNotLiveRegion = SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion)

internal fun hasHint(hint: String) = SemanticsMatcher.expectValue(SemanticsProperties.HintText, hint)

internal typealias SearchResponse = DomainResult<List<Place>, WeatherError>

/** Places by query (as the view model normalises it); anything else finds nothing. */
internal fun answers(vararg byQuery: Pair<String, List<Place>>): (String) -> SearchResponse {
    val table = byQuery.toMap()
    return { query -> DomainResult.Success(table[query].orEmpty()) }
}

/**
 * Lets typing reach the view model, the debounce run out and the result come back to the screen. The view model works
 * on the Robolectric main looper; its search work runs on [presentation], a test dispatcher moved here explicitly (no
 * `advanceUntilIdle`: the dashboard re-evaluates forecasts on a timer).
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun ComposeTestRule.settle(presentation: TestDispatcher) {
    repeat(SETTLE_ROUNDS) {
        waitForIdle()
        presentation.scheduler.advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS + 1)
        presentation.scheduler.runCurrent()
    }
    waitForIdle()
}

/** Only lets the screen and the view model's synchronous part run: a search stays pending. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun ComposeTestRule.typeWithoutSettling(presentation: TestDispatcher) {
    waitForIdle()
    presentation.scheduler.runCurrent()
    waitForIdle()
}

private const val SETTLE_ROUNDS = 3
