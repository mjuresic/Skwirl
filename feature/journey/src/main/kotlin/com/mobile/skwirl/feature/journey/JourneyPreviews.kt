package com.mobile.skwirl.feature.journey

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.mobile.skwirl.core.designsystem.preview.PreviewSkwirl
import com.mobile.skwirl.core.designsystem.preview.SkwirlPreviewSurface
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.JourneyPlanError
import com.mobile.skwirl.core.domain.journey.RouteProviderError
import com.mobile.skwirl.core.domain.journey.RouteSource
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

private const val DEMO_KILOMETERS = 186.0
private const val DEMO_DRIVE_MINUTES = 140L
private val PreviewZone = ZoneId.of("Europe/Zagreb")
private val PreviewDraft =
    JourneyDraft(
        origin = Place("Krk", PreviewZone, Coordinates.of(0.0, 0.0)),
        stops = listOf(StopDraft(0, Place("Rijeka", PreviewZone, Coordinates.of(0.0, 1.0)), "30")),
        destination = Place("Zagreb", PreviewZone, Coordinates.of(0.0, 2.0)),
        departure = Instant.parse("2026-01-02T09:00:00Z"),
    )

@PreviewSkwirl
@Composable
private fun EmptyPlannerPreview() {
    SkwirlTheme(reduceMotion = true) {
        JourneyPlanner(JourneyUiState(), JourneyActions())
    }
}

@Preview(widthDp = 840, heightDp = 760, locale = "hr")
@Composable
private fun LoadingPlannerPreview() {
    SkwirlTheme(darkTheme = true, reduceMotion = true) {
        JourneyPlanner(JourneyUiState(PreviewDraft, PlanningState.Loading), JourneyActions())
    }
}

@Preview(widthDp = 390, heightDp = 840)
@Composable
private fun UnavailablePlannerPreview() {
    val error = JourneyPlanError.Routing(RouteProviderError.RoutingUnavailable)
    SkwirlTheme(reduceMotion = true) {
        JourneyPlanner(JourneyUiState(PreviewDraft.copy(stops = emptyList()), PlanningState.Failed(error)), JourneyActions())
    }
}

@Preview(widthDp = 390)
@Composable
private fun DemoRoutePreview() {
    SkwirlPreviewSurface {
        RoutePreview(PreviewRoute(DEMO_KILOMETERS, Duration.ofMinutes(DEMO_DRIVE_MINUTES), RouteSource.DEMO_FIXTURE, approximate = true))
    }
}

@Preview(widthDp = 390, heightDp = 500)
@Composable
private fun SearchPlannerPreview() {
    val places =
        listOf(
            Place("Springfield", PreviewZone, Coordinates.of(0.0, 0.0), "Illinois", "United States"),
            Place("Springfield", PreviewZone, Coordinates.of(0.0, 1.0), "Missouri", "United States"),
        )
    SkwirlTheme(reduceMotion = true) {
        Surface {
            JourneyPlacePicker(
                state = JourneySearchState(PlaceSlot.Destination, "Springfield", SearchStatus.Matches(places)),
                fieldLabel = "To",
                actions = PickerActions(),
            )
        }
    }
}
