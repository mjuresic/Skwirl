package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.component.AtmosphereBackground
import com.mobile.skwirl.core.designsystem.component.MascotPose
import com.mobile.skwirl.core.designsystem.component.MascotRemark
import com.mobile.skwirl.core.designsystem.component.SKWIRL_MASCOT_ASPECT
import com.mobile.skwirl.core.designsystem.component.SkwirlMascot
import com.mobile.skwirl.core.designsystem.component.WeatherSceneLayer
import com.mobile.skwirl.core.designsystem.component.WeatherSceneSpec
import com.mobile.skwirl.core.designsystem.component.rememberSkwirlMascotEntrance
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.theme.Atmosphere
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.isLargeFont
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.HourUi
import com.mobile.skwirl.feature.weather.dashboard.MascotChatter
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import com.mobile.skwirl.feature.weather.dashboard.mascotLineRes
import com.mobile.skwirl.feature.weather.dashboard.mascotPose
import com.mobile.skwirl.feature.weather.dashboard.rememberMascotChatter
import com.mobile.skwirl.feature.weather.dashboard.weatherScene
import kotlin.math.PI
import kotlin.math.sin

/**
 * The condition × day/night atmosphere (`unknown` for loading, error and empty states) with a brief weather scene on
 * top. Decorative.
 */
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
    val daypart = content?.heroDaypart() ?: Daypart.DAY
    val place = placeOf(state)?.name
    AtmosphereBackground(
        atmosphere = atmosphere,
        daypart = daypart,
        arrivalKey = place,
        modifier = Modifier.fillMaxSize(),
    ) {
        // Plays once per place and per scene change (not on every refresh), then the sky is still.
        WeatherSceneLayer(
            spec = content?.weatherScene(daypart) ?: WeatherSceneSpec.None,
            playKey = place,
            modifier = Modifier.fillMaxSize().testTag(WEATHER_SCENE_TAG),
        )
    }
}

internal const val WEATHER_SCENE_TAG = "weatherScene"

/**
 * Banner and hero on the atmosphere, under the pinned app bar: only `hero*` colours and solid banners.
 */
@Composable
internal fun HeroArea(
    state: WeatherUiState,
    width: WidthClass,
    entrance: DashboardEntrance,
    top: HeroTop,
    onRefresh: () -> Unit,
) {
    val content = state as? WeatherUiState.Content
    val daypart = content?.heroDaypart() ?: Daypart.DAY
    val heroFocus = remember { FocusRequester() }
    val mascot = heroMascot(state, daypart, width)
    val chatter = rememberMascotChatter(placeOf(state)?.name)
    val endInset = mascot?.let { it.height * SKWIRL_MASCOT_ASPECT + SkwirlTheme.spacing.space2 } ?: 0.dp
    Box(Modifier.fillMaxWidth()) {
        Box(
            modifier =
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .align(Alignment.TopCenter)
                    .widthIn(max = contentMaxWidth(width))
                    .fillMaxWidth()
                    .padding(horizontal = margin(width)),
        ) {
            Column(Modifier.padding(bottom = DashboardDimens.HeroBottom + DashboardDimens.AtmosphereUnderSheet)) {
                Spacer(Modifier.height(top.space))
                LoadStatus(top.status)
                if (content != null) {
                    // The banner's busy action already says "Refreshing…"; the line is only for when there is no banner.
                    if (content.isRefreshing && content.bannerMessage == null) RefreshingText()
                    Spacer(Modifier.height(SkwirlTheme.spacing.space2))
                    DashboardBanner(
                        banner = content.bannerMessage,
                        refreshing = content.isRefreshing,
                        onRefresh = onRefresh,
                        onFocusedBannerDismiss = { heroFocus.requestFocus() },
                    )
                    EntranceGroup(entrance, index = 0) {
                        HeroBlock(
                            place = content.place,
                            hero = content.hero,
                            attribution = content.attribution,
                            daypart = daypart,
                            wide = width != WidthClass.COMPACT,
                            heroFocus = heroFocus,
                            remark = mascotRemark(content, daypart, chatter),
                            endInset = endInset,
                        )
                    }
                } else if (state is WeatherUiState.Loading) {
                    Spacer(Modifier.height(SkwirlTheme.spacing.space2))
                    Text(
                        text = stringResource(R.string.weather_loading),
                        style = SkwirlTheme.textStyles.heroCondition,
                        color = SkwirlTheme.colors.heroOnVariant,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
            }
            if (mascot != null) StandingMascot(mascot, placeOf(state)?.name, chatter, Modifier.align(Alignment.BottomEnd))
        }
    }
}

/**
 * The mascot's line under the hero summary, only with current conditions (that is what it comments on). While the
 * mascot chats (V-003) it says that line instead. The line is then a polite live region, so TalkBack reads each reply.
 */
private fun mascotRemark(
    content: WeatherUiState.Content,
    daypart: Daypart,
    chatter: MascotChatter,
): (@Composable () -> Unit)? {
    if (content.hero.conditions == null) return null
    val weatherLine = mascotLineRes(content.mascotPose(daypart))
    return {
        val chat = chatter.lineRes
        MascotRemark(
            text = stringResource(chat ?: weatherLine),
            modifier =
                Modifier.testTag(MASCOT_REMARK_TAG).semantics {
                    if (chat != null) liveRegion = LiveRegionMode.Polite
                },
        )
    }
}

/**
 * Stands on the sheet: the feet overlap its top edge a little (the hero draws above it). One entrance per place.
 * A button (V-003): each tap makes the mascot chat ([chatter]) with a little squash; the act starts with a hop and a
 * spin. Both are skipped under reduced motion, and the reply text says the same.
 */
@Composable
private fun StandingMascot(
    mascot: HeroMascot,
    placeKey: String?,
    chatter: MascotChatter,
    modifier: Modifier = Modifier,
) {
    val progress = key(placeKey) { rememberSkwirlMascotEntrance(visible = true) }
    val antics = rememberMascotAntics(chatter)
    val hop = SkwirlTheme.spacing.space6
    val mascotName = stringResource(R.string.weather_mascot_name)
    SkwirlMascot(
        pose = mascot.pose,
        height = mascot.height,
        progress = progress,
        modifier =
            modifier
                .testTag(HERO_MASCOT_TAG)
                .padding(bottom = DashboardDimens.AtmosphereUnderSheet - DashboardDimens.MascotFooting)
                .skwirlFocusRing(SkwirlTheme.colors.heroAccent)
                .clickable(
                    interactionSource = null,
                    // The squash and the reply are the feedback; a ripple box around the artwork would look broken.
                    indication = null,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.weather_mascot_tap_action),
                    onClick = chatter::tap,
                ).semantics { contentDescription = mascotName }
                .graphicsLayer {
                    transformOrigin = MascotFeet
                    val squash = antics.squash()
                    scaleX = 1f + squash * SQUASH_WIDEN
                    scaleY = 1f - squash * SQUASH_FLATTEN
                    val spin = antics.spin()
                    rotationY = spin * FULL_TURN
                    translationY = -sin(PI.toFloat() * spin) * hop.toPx()
                },
    )
}

/** Test tag of the mascot standing on the sheet, and of its remark. */
internal const val HERO_MASCOT_TAG = "heroMascot"
internal const val MASCOT_REMARK_TAG = "mascotRemark"

@Immutable
private data class HeroMascot(
    val pose: MascotPose,
    val height: Dp,
)

/**
 * The weather-aware mascot beside the hero, only with current conditions: the hero is then always taller than the
 * mascot, so it never reaches the top bar. None with large text (the hero stacks and needs the width), while loading,
 * for an error or the welcome state (short heroes; the welcome sheet has its own mascot).
 */
@Composable
private fun heroMascot(
    state: WeatherUiState,
    daypart: Daypart,
    width: WidthClass,
): HeroMascot? {
    if (isLargeFont() || state !is WeatherUiState.Content || state.hero.conditions == null) return null
    val pose = state.mascotPose(daypart)
    val height = if (width == WidthClass.COMPACT) SkwirlTheme.sizes.mascotHero else SkwirlTheme.sizes.mascotHeroWide
    return HeroMascot(pose, height)
}

/**
 * What sits above the hero: [space] for the pinned app bar, and [status], the polite announcement of the load
 * ("Loading forecast", then "Forecast loaded for Split" once).
 */
@Immutable
internal data class HeroTop(
    val space: Dp,
    val status: String?,
)

/** Test tag of the load announcement. */
internal const val LOAD_STATUS_TAG = "loadStatus"

/**
 * A polite live region that speaks [status] when it changes; nothing is drawn (the visible state says the same). Absent
 * when there is nothing to announce, so it is not a stray stop for TalkBack.
 */
@Composable
private fun LoadStatus(status: String?) {
    if (status == null) return
    Box(
        Modifier
            .testTag(LOAD_STATUS_TAG)
            .size(DashboardDimens.StatusNode)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = status
            },
    )
}

@Composable
private fun RefreshingText() {
    Text(
        text = stringResource(R.string.weather_refreshing),
        style = SkwirlTheme.typography.bodySmall,
        color = SkwirlTheme.colors.heroOnVariant,
    )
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
