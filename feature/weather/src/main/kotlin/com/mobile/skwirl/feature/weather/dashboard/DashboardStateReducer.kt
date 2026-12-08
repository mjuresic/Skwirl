package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import java.time.Duration
import java.time.Instant
import java.util.Locale

/**
 * A refresh asked for through the state holder: running, or ended with [failure] at [endedAt]. Deliberately not a data
 * class, so each attempt is distinct and a finished one can only replace its own running state.
 */
internal class RefreshAttempt(
    val place: Place,
    val isRunning: Boolean,
    val failure: WeatherError? = null,
    val endedAt: Instant? = null,
)

/**
 * Turns repository snapshots into [WeatherUiState]. Remembers the visible banner because a refresh must not make one
 * appear or disappear (SCREENS.md §1.4); everything else depends only on the arguments. Not thread-safe: one collector.
 */
internal class DashboardStateReducer {
    private var shownBanner: ShownBanner? = null

    private data class ShownBanner(
        val place: Place,
        val kind: BannerKind,
    )

    fun reduce(
        snapshot: ForecastSnapshot,
        attempt: RefreshAttempt?,
        now: Instant,
        locale: Locale,
        isOnline: Boolean = true,
    ): WeatherUiState {
        val own = attempt?.takeIf { it.place == snapshot.place }
        val isRefreshing = snapshot.isRefreshing || own?.isRunning == true
        val error = snapshot.lastError ?: own?.failureStillApplying(snapshot.forecast)
        val forecast = snapshot.forecast
        // Without content no banner is visible, so there is none to keep.
        if (forecast == null) shownBanner = null
        return when {
            forecast != null -> {
                content(ForecastMoment(forecast, now), isRefreshing, isOnline, error, locale)
            }

            isRefreshing -> {
                WeatherUiState.Loading(snapshot.place.toUi())
            }

            // Idle with nothing to show and no reason given must still not look like loading.
            else -> {
                val resolvedError =
                    error ?: if (!isOnline) WeatherError.Network(NetworkFailureKind.OFFLINE) else WeatherError.Unknown()
                WeatherUiState.Error(snapshot.place.toUi(), resolvedError)
            }
        }
    }

    /** A forecast retrieved after the failure supersedes it. */
    private fun RefreshAttempt.failureStillApplying(forecast: Forecast?): WeatherError? {
        val superseded = forecast != null && endedAt != null && forecast.retrievedAt.isAfter(endedAt)
        return failure.takeUnless { superseded }
    }

    private fun content(
        moment: ForecastMoment,
        isRefreshing: Boolean,
        isOnline: Boolean,
        error: WeatherError?,
        locale: Locale,
    ): WeatherUiState.Content {
        val formatter = WeatherFormatter(locale, moment.zone, moment.today)
        val staleness = StalenessUi(moment.stalenessLevel(), ageOf(moment.freshness.age))
        val kind = bannerKind(moment, isRefreshing, isOnline, error, staleness.level)
        return WeatherUiState.Content(
            place = moment.forecast.place.toUi(),
            hero = moment.hero(formatter),
            hourly = moment.hourly(formatter),
            daily = moment.daily(formatter),
            details = moment.details(formatter),
            attribution = moment.attribution(),
            isRefreshing = isRefreshing,
            staleness = staleness,
            bannerMessage = kind?.let { BannerUi(it, formatter.timestamp(moment.forecast.retrievedAt), staleness.age) },
        )
    }

    private fun ForecastMoment.stalenessLevel(): StalenessLevel =
        when {
            freshness.isForecastStale || freshness.isBeyondCoverage -> StalenessLevel.FORECAST_STALE
            showsCurrentBlock && freshness.isCurrentStale -> StalenessLevel.CURRENT_STALE
            else -> StalenessLevel.NONE
        }

    private fun bannerKind(
        moment: ForecastMoment,
        isRefreshing: Boolean,
        isOnline: Boolean,
        error: WeatherError?,
        level: StalenessLevel,
    ): BannerKind? {
        val place = moment.forecast.place
        val kind =
            when {
                // Keep what was visible, even once a newer forecast is in; show nothing new until the refresh ends.
                isRefreshing -> shownBanner?.takeIf { it.place == place }?.kind

                !isOnline || error?.isOffline == true -> BannerKind.OFFLINE

                error != null -> BannerKind.REFRESH_FAILED

                level != StalenessLevel.NONE -> BannerKind.OUT_OF_DATE

                else -> null
            }
        shownBanner = kind?.let { ShownBanner(place, it) }
        return kind
    }
}

/** Whole minutes, hours or days since retrieval, as the banner and saved rows show it ("2 h ago"). */
internal fun ageOf(age: Duration): AgeUi =
    when {
        age.toMinutes() < 1 -> AgeUi(AgeUnit.JUST_NOW, 0)
        age.toHours() < 1 -> AgeUi(AgeUnit.MINUTES, age.toMinutes().toInt())
        age.toDays() < 1 -> AgeUi(AgeUnit.HOURS, age.toHours().toInt())
        else -> AgeUi(AgeUnit.DAYS, age.toDays().toInt())
    }
