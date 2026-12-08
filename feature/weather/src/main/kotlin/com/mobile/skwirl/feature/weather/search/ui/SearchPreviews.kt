package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.mobile.skwirl.core.designsystem.preview.PreviewSkwirl
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.location.CurrentLocationControls
import com.mobile.skwirl.feature.weather.location.CurrentLocationState
import com.mobile.skwirl.feature.weather.search.PlaceSearchUiState

// Previews of every search state (W-011): light, dark, 200 % font, compact and expanded via @PreviewSkwirl. Reduced
// motion and no autofocus, so each shows its resting frame.

private val NoActions = PlaceSearchActions(onBack = {}, onSelect = {}, onRetry = {}, onClearRecents = {})

@Composable
private fun SearchPreview(
    state: PlaceSearchUiState,
    location: CurrentLocationState = CurrentLocationState.IDLE,
) {
    SkwirlTheme(reduceMotion = true) {
        PlaceSearch(
            state = state,
            query = rememberTextFieldState(state.query),
            actions = NoActions,
            focusField = false,
            location = CurrentLocationControls(location, {}, {}, {}, {}, {}),
        )
    }
}

@PreviewSkwirl
@Composable
private fun ResultsPreview() = SearchPreview(SearchSamples.results)

@PreviewSkwirl
@Composable
private fun RecentPreview() = SearchPreview(SearchSamples.recent)

@Preview(name = "Idle", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun IdlePreview() = SearchPreview(SearchSamples.idle)

@Preview(name = "Loading with previous results", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun LoadingPreview() = SearchPreview(SearchSamples.loadingWithPrevious)

@Preview(name = "No match", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun EmptyPreview() = SearchPreview(SearchSamples.empty)

@Preview(name = "Offline", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun OfflinePreview() = SearchPreview(SearchSamples.offline)

@Preview(name = "Error", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun ErrorPreview() = SearchPreview(SearchSamples.error)

@PreviewSkwirl
@Composable
private fun LocationBlockedPreview() = SearchPreview(SearchSamples.recent, CurrentLocationState.PERMANENTLY_DENIED)

@Preview(name = "Location rationale", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun LocationRationalePreview() = SearchPreview(SearchSamples.recent, CurrentLocationState.RATIONALE)

@Preview(name = "Finding location", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun LocatingPreview() = SearchPreview(SearchSamples.idle, CurrentLocationState.LOCATING)
