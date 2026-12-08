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
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
 * Appearing banners never steal focus. Activating the banner's refresh action while focused keeps focus on the banner
 * container while the button is disabled, so keyboard users can either stay on the banner or move focus elsewhere; when
 * the banner disappears while it still holds focus, [onFocusedBannerDismiss] moves focus to the hero.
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
    val focusTracker = rememberBannerFocus(banner != null, refreshing, onRefresh, onFocusedBannerDismiss)

    AnimatedVisibility(
        visible = banner != null,
        modifier = modifier.then(focusTracker.containerModifier),
        enter = if (motion.reduced) EnterTransition.None else expandVertically(motion.standard()) + fadeIn(motion.standard()),
        exit = if (motion.reduced) ExitTransition.None else shrinkVertically(motion.standard()) + fadeOut(motion.standard()),
    ) {
        val current = shown ?: return@AnimatedVisibility
        AnimatedContent(
            targetState = current,
            contentKey = { it.kind },
            transitionSpec = { fadeIn(motion.standard()) togetherWith fadeOut(motion.standard()) },
            label = "bannerKind",
        ) { target ->
            Column(
                modifier =
                    Modifier
                        .focusRequester(focusTracker.requester)
                        .focusable(enabled = refreshing),
            ) {
                BannerContent(target, refreshing, focusTracker.onTriggerRefresh)
                Spacer(Modifier.height(SkwirlTheme.spacing.space4))
            }
        }
    }
}

private class BannerFocusTracker(
    val requester: FocusRequester,
    val containerModifier: Modifier,
    val onTriggerRefresh: () -> Unit,
)

@Composable
private fun rememberBannerFocus(
    bannerVisible: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onFocusedBannerDismiss: () -> Unit,
): BannerFocusTracker {
    val requester = remember { FocusRequester() }
    var bannerFocused by remember { mutableStateOf(false) }
    var holdFocusWhileRefreshing by remember { mutableStateOf(false) }
    val currentOnDismiss by rememberUpdatedState(onFocusedBannerDismiss)
    val currentVisible by rememberUpdatedState(bannerVisible)
    val currentRefreshing by rememberUpdatedState(refreshing)

    LaunchedEffect(bannerVisible, refreshing) {
        when {
            !bannerVisible -> {
                val shouldRestore = bannerFocused || holdFocusWhileRefreshing
                bannerFocused = false
                holdFocusWhileRefreshing = false
                if (shouldRestore) currentOnDismiss()
            }

            refreshing && holdFocusWhileRefreshing -> {
                holdFocusWhileRefreshing = false
                requester.requestFocus()
            }

            !refreshing -> {
                holdFocusWhileRefreshing = false
            }
        }
    }

    val containerModifier =
        remember {
            Modifier
                .onFocusChanged { focus ->
                    if (focus.hasFocus) {
                        bannerFocused = true
                    } else if (bannerFocused) {
                        bannerFocused = false
                        when {
                            !currentVisible -> {
                                holdFocusWhileRefreshing = false
                                currentOnDismiss()
                            }

                            !currentRefreshing -> {
                                holdFocusWhileRefreshing = false
                            }
                        }
                    }
                }.focusGroup()
        }

    val triggerRefresh =
        remember(onRefresh) {
            {
                if (bannerFocused) holdFocusWhileRefreshing = true
                onRefresh()
            }
        }

    return remember(requester, containerModifier, triggerRefresh) {
        BannerFocusTracker(requester, containerModifier, triggerRefresh)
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
