package com.mobile.skwirl.feature.weather.dashboard

import androidx.compose.runtime.Immutable
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError

/** What the Weather home screen shows (docs/design/SCREENS.md §1.4). Exactly one of these is current at any time. */
@Immutable
sealed interface WeatherUiState {
    /** No place is selected: the welcome state. */
    data object NoPlace : WeatherUiState

    /** Nothing to show yet and a load is under way. [place] is `null` only until the selection is known. */
    @Immutable
    data class Loading(
        val place: PlaceUi?,
    ) : WeatherUiState

    /** Nothing cached and the load failed. Offer [WeatherDashboardViewModel.retry]. */
    @Immutable
    data class Error(
        val place: PlaceUi,
        val error: WeatherError,
    ) : WeatherUiState {
        val isOffline: Boolean
            get() = error.isOffline
    }

    /**
     * A forecast to render, possibly old or partial. Every list is built once per state and never mutated.
     *
     * @property isRefreshing content stays as it is; show progress and disable refresh, including the banner action.
     * @property bannerMessage the single banner to show, or `null`.
     */
    @Immutable
    data class Content(
        val place: PlaceUi,
        val hero: HeroUi,
        val hourly: HourlyUi,
        val daily: DailyUi,
        val details: DetailsUi,
        val attribution: AttributionUi,
        val isRefreshing: Boolean,
        val staleness: StalenessUi,
        val bannerMessage: BannerUi?,
    ) : WeatherUiState
}

/**
 * How old the *displayed* data is. [StalenessLevel.CURRENT_STALE] applies only while the hero shows the current
 * conditions block (15 min rule); otherwise only the 60 min forecast rule counts.
 */
@Immutable
data class StalenessUi(
    val level: StalenessLevel,
    val age: AgeUi,
)

enum class StalenessLevel {
    NONE,
    CURRENT_STALE,
    FORECAST_STALE,
}

/** Ordered by priority: only the first that applies is shown. */
enum class BannerKind {
    OFFLINE,
    REFRESH_FAILED,
    OUT_OF_DATE,
}

/** The banner's wording follows [kind]; [age] and [retrievedAt] describe the forecast being shown. */
@Immutable
data class BannerUi(
    val kind: BannerKind,
    val retrievedAt: TimestampUi,
    val age: AgeUi,
)

/** One-off outcome of a refresh the user asked for, delivered once through [WeatherDashboardViewModel.messages]. */
@Immutable
sealed interface WeatherMessage {
    data object ForecastUpdated : WeatherMessage

    /** For [WeatherError.RateLimited], `retryAfter` is the wait remaining when this was sent. */
    @Immutable
    data class RefreshFailed(
        val error: WeatherError,
    ) : WeatherMessage
}

internal val WeatherError.isOffline: Boolean
    get() = this is WeatherError.Network && kind == NetworkFailureKind.OFFLINE
