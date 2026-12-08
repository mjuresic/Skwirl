package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import com.mobile.skwirl.core.designsystem.component.BannerTone
import com.mobile.skwirl.core.designsystem.component.SkwirlAction
import com.mobile.skwirl.core.designsystem.component.StaleBanner
import com.mobile.skwirl.core.designsystem.component.StatusBanner
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.BannerKind
import com.mobile.skwirl.feature.weather.dashboard.BannerUi

/**
 * The one status banner (SCREENS.md §1.4), solid on the atmosphere. It expands in and shrinks out, and a change of kind
 * crossfades keyed on the kind only, so the ticking age is never animated or announced again (MOTION.md §6). The last
 * banner is kept during the exit. While refreshing, the action is disabled and says "Refreshing…".
 *
 * Appearing banners never steal focus; when a focused banner disappears (including after its action became disabled
 * while refreshing and nothing else took focus), [onFocusedBannerDismiss] moves focus to the hero.
 */
@Composable
internal fun DashboardBanner(
    banner: BannerUi?,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onFocusedBannerDismiss: () -> Unit = {},
) {
    val motion = SkwirlTheme.motion
    var shown by remember { mutableStateOf(banner) }
    if (banner != null) shown = banner
    var bannerFocused by remember { mutableStateOf(false) }
    var lostFocusWhileRefreshing by remember { mutableStateOf(false) }
    val currentOnDismiss by rememberUpdatedState(onFocusedBannerDismiss)
    val currentRefreshing by rememberUpdatedState(refreshing)
    val bannerVisible by rememberUpdatedState(banner != null)

    LaunchedEffect(banner != null, refreshing) {
        if (banner == null) {
            if (bannerFocused || lostFocusWhileRefreshing) {
                bannerFocused = false
                lostFocusWhileRefreshing = false
                currentOnDismiss()
            }
        } else if (!refreshing) {
            lostFocusWhileRefreshing = false
        }
    }

    AnimatedVisibility(
        visible = banner != null,
        modifier =
            modifier.onFocusChanged { focus ->
                if (focus.hasFocus) {
                    bannerFocused = true
                    lostFocusWhileRefreshing = false
                } else if (bannerFocused) {
                    bannerFocused = false
                    when {
                        !bannerVisible -> currentOnDismiss()
                        currentRefreshing -> lostFocusWhileRefreshing = true
                    }
                }
            },
        enter = if (motion.reduced) EnterTransition.None else expandVertically(motion.standard()) + fadeIn(motion.standard()),
        exit = if (motion.reduced) ExitTransition.None else shrinkVertically(motion.standard()) + fadeOut(motion.standard()),
    ) {
        val current = shown ?: return@AnimatedVisibility
        val triggerRefresh =
            remember(onRefresh) {
                {
                    if (bannerFocused) lostFocusWhileRefreshing = true
                    onRefresh()
                }
            }
        AnimatedContent(
            targetState = current,
            contentKey = { it.kind },
            transitionSpec = { fadeIn(motion.standard()) togetherWith fadeOut(motion.standard()) },
            label = "bannerKind",
        ) { target ->
            Column {
                BannerContent(target, refreshing, triggerRefresh)
                Spacer(Modifier.height(SkwirlTheme.spacing.space4))
            }
        }
    }
}

@Composable
private fun BannerContent(
    banner: BannerUi,
    refreshing: Boolean,
    onRefresh: () -> Unit,
) {
    val age = banner.age.display()
    val time = banner.retrievedAt.display()
    val refreshingText = stringResource(R.string.weather_refreshing)
    when (banner.kind) {
        BannerKind.OUT_OF_DATE -> {
            StaleBanner(ageText = age, timeText = time, onRefresh = onRefresh, refreshing = refreshing)
        }

        BannerKind.OFFLINE -> {
            StatusBanner(
                title = stringResource(R.string.weather_banner_offline_title),
                detail = stringResource(R.string.weather_banner_offline_detail, age, time),
                iconRes = SkwirlIcons.Offline,
                action =
                    SkwirlAction(
                        label = if (refreshing) refreshingText else stringResource(R.string.weather_refresh_short),
                        onClick = onRefresh,
                        contentDescription = stringResource(R.string.weather_refresh),
                        enabled = !refreshing,
                        stateDescription = refreshingText.takeIf { refreshing },
                    ),
            )
        }

        BannerKind.REFRESH_FAILED -> {
            StatusBanner(
                title = stringResource(R.string.weather_banner_failed_title),
                detail = stringResource(R.string.weather_banner_failed_detail, time),
                iconRes = SkwirlIcons.Error,
                tone = BannerTone.FAILURE,
                action =
                    SkwirlAction(
                        label = if (refreshing) refreshingText else stringResource(R.string.weather_action_retry),
                        onClick = onRefresh,
                        contentDescription = stringResource(R.string.weather_action_retry_description),
                        enabled = !refreshing,
                        stateDescription = refreshingText.takeIf { refreshing },
                    ),
            )
        }
    }
}
