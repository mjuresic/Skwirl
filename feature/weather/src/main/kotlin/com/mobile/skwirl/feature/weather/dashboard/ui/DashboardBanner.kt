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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
 */
@Composable
internal fun DashboardBanner(
    banner: BannerUi?,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = SkwirlTheme.motion
    var shown by remember { mutableStateOf(banner) }
    if (banner != null) shown = banner
    AnimatedVisibility(
        visible = banner != null,
        modifier = modifier,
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
            Column {
                BannerContent(target, refreshing, onRefresh)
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
                        label = stringResource(R.string.weather_refresh_short),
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
                        label = stringResource(R.string.weather_action_retry),
                        onClick = onRefresh,
                        contentDescription = stringResource(R.string.weather_action_retry_description),
                        enabled = !refreshing,
                        stateDescription = refreshingText.takeIf { refreshing },
                    ),
            )
        }
    }
}
