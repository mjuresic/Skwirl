package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mobile.skwirl.core.designsystem.component.AtmosphereBackground
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.theme.Atmosphere
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.HourUi
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState

/** The condition × day/night atmosphere; `unknown` for loading, error and empty states. Decorative. */
@Composable
internal fun DashboardSky(state: WeatherUiState) {
    val content = state as? WeatherUiState.Content
    val atmosphere =
        content?.let {
            Atmosphere.of(
                it.hero.conditions
                    ?.condition
                    .iconType(),
            )
        } ?: Atmosphere.UNKNOWN
    AtmosphereBackground(
        atmosphere = atmosphere,
        daypart = content?.heroDaypart() ?: Daypart.DAY,
        arrivalKey = placeOf(state)?.name,
        modifier = Modifier.fillMaxSize(),
    ) {}
}

/** App bar, refresh progress, banner and hero, on the atmosphere: only `hero*` colours and solid banners. */
@Composable
internal fun HeroArea(
    state: WeatherUiState,
    width: WidthClass,
    entrance: DashboardEntrance,
    onRefresh: () -> Unit,
) {
    val content = state as? WeatherUiState.Content
    val daypart = content?.heroDaypart() ?: Daypart.DAY
    val place = placeOf(state)
    Box(Modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .align(Alignment.TopCenter)
                    .widthIn(max = contentMaxWidth(width))
                    .fillMaxWidth()
                    .padding(horizontal = margin(width))
                    .padding(bottom = DashboardDimens.HeroBottom + DashboardDimens.AtmosphereUnderSheet),
        ) {
            TopBar(placeName = place?.name, content = content, onRefresh = onRefresh)
            if (content != null) {
                RefreshingLine(content.isRefreshing)
                Spacer(Modifier.height(SkwirlTheme.spacing.space2))
                DashboardBanner(banner = content.bannerMessage, refreshing = content.isRefreshing, onRefresh = onRefresh)
                EntranceGroup(entrance, index = 0) {
                    HeroBlock(content.place, content.hero, content.attribution, daypart, wide = width != WidthClass.COMPACT)
                }
            } else if (state is WeatherUiState.Loading) {
                Spacer(Modifier.height(SkwirlTheme.spacing.space2))
                Text(
                    text = stringResource(R.string.weather_loading),
                    style = SkwirlTheme.textStyles.heroCondition,
                    color = SkwirlTheme.colors.heroOnVariant,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

/** App bar row on the atmosphere: the place as a heading and the Refresh action (disabled while refreshing). */
@Composable
private fun TopBar(
    placeName: String?,
    content: WeatherUiState.Content?,
    onRefresh: () -> Unit,
) {
    val colors = SkwirlTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = DashboardDimens.TopBar),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = placeName ?: stringResource(R.string.weather_home_title),
            style = SkwirlTheme.typography.headlineSmall,
            color = colors.heroOn,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (content != null) {
            val refreshing = stringResource(R.string.weather_refreshing)
            IconButton(
                onClick = onRefresh,
                enabled = !content.isRefreshing,
                colors = IconButtonDefaults.iconButtonColors(contentColor = colors.heroOn, disabledContentColor = colors.heroOnVariant),
                modifier =
                    Modifier
                        .skwirlFocusRing(colors.heroAccent)
                        .semantics { if (content.isRefreshing) stateDescription = refreshing },
            ) {
                Icon(
                    painter = painterResource(R.drawable.weather_ic_refresh),
                    contentDescription = stringResource(R.string.weather_refresh),
                )
            }
        }
    }
}

/** "Refreshing…" with a thin acorn progress line under the app bar (SCREENS.md §1.4); the text carries the state. */
@Composable
private fun RefreshingLine(refreshing: Boolean) {
    if (!refreshing) return
    Column(Modifier.fillMaxWidth()) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            color = SkwirlTheme.colors.heroAccent,
            trackColor = Color.Transparent,
        )
        Spacer(Modifier.height(SkwirlTheme.spacing.space1))
        Text(
            text = stringResource(R.string.weather_refreshing),
            style = SkwirlTheme.typography.bodySmall,
            color = SkwirlTheme.colors.heroOnVariant,
        )
    }
}

/** Day or night for an hour's icon, from today's sunrise and sunset. */
@Composable
internal fun rememberHourDaypart(content: WeatherUiState.Content): (HourUi) -> Daypart {
    val sunrise = content.details.sunrise?.instant
    val sunset = content.details.sunset?.instant
    return { hour: HourUi -> daypartAt(hour.instant, sunrise, sunset) }
}

/** The hero's daypart: its valid time, or the local time when no forecast covers now. */
internal fun WeatherUiState.Content.heroDaypart(): Daypart =
    daypartAt(hero.conditions?.validAt?.instant ?: hero.localTime.instant, details.sunrise?.instant, details.sunset?.instant)
