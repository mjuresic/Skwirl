package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.mobile.skwirl.core.designsystem.component.ErrorRetry
import com.mobile.skwirl.core.designsystem.component.MascotPose
import com.mobile.skwirl.core.designsystem.component.SkwirlMascot
import com.mobile.skwirl.core.designsystem.component.rememberSkwirlMascotEntrance
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState

private const val SKELETON_HOURS = 5
private const val SKELETON_DAYS = 7

/** Test tag of the loading skeleton. */
internal const val SKELETON_TAG = "loadingSkeleton"

/**
 * Static loading skeleton on the sheet (VISUAL_DIRECTION.md §4.1): a heading bar, 5 hour columns and 7 day rows in
 * `tile` with 4 dp corners, sized like the content so nothing jumps. No shimmer. Hidden from TalkBack: the hero already
 * says "Loading forecast".
 */
@Composable
internal fun LoadingSkeleton(
    margin: Dp,
    modifier: Modifier = Modifier,
) {
    val block = SkwirlTheme.colors.tile
    val shape = SkwirlTheme.shapes.extraSmall
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = margin)
                .testTag(SKELETON_TAG)
                .clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3),
    ) {
        Box(Modifier.size(DashboardDimens.SkeletonTitleWidth, DashboardDimens.SkeletonTitle).background(block, shape))
        Row(horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space4)) {
            repeat(SKELETON_HOURS) {
                Box(Modifier.size(DashboardDimens.SkeletonHourWidth, DashboardDimens.SkeletonHourHeight).background(block, shape))
            }
        }
        Spacer(Modifier.height(DashboardDimens.SectionGap - SkwirlTheme.spacing.space3))
        Box(Modifier.size(DashboardDimens.SkeletonTitleWidth, DashboardDimens.SkeletonTitle).background(block, shape))
        repeat(SKELETON_DAYS) {
            Row(
                modifier = Modifier.fillMaxWidth().height(SkwirlTheme.sizes.rowMinHeight - SkwirlTheme.spacing.space3),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3),
            ) {
                Box(Modifier.size(DashboardDimens.DayLabelMinTight, DashboardDimens.SkeletonLine).background(block, shape))
                Box(Modifier.size(SkwirlTheme.sizes.iconControl).background(block, shape))
                Box(Modifier.weight(1f).height(SkwirlTheme.sizes.rangeFillHeight).background(block, shape))
                Box(Modifier.width(DashboardDimens.DayTemperature).height(DashboardDimens.SkeletonLine).background(block, shape))
            }
        }
    }
}

/** Error or offline with nothing cached: the error block on the sheet, with the cause in plain words. */
@Composable
internal fun DashboardError(
    state: WeatherUiState.Error,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val offline = state.isOffline
    ErrorRetry(
        title = stringResource(if (offline) R.string.weather_error_offline_title else R.string.weather_error_title),
        message =
            if (offline) {
                stringResource(R.string.weather_error_offline_message, state.place.name)
            } else {
                stringResource(state.error.messageRes())
            },
        onRetry = onRetry,
        retryDescription = stringResource(R.string.weather_error_retry_description),
        modifier = modifier,
        illustration = if (offline) ({ StateIllustration(SkwirlIcons.Offline) }) else ({ StateIllustration(SkwirlIcons.Error) }),
    )
}

/** The cause of a failed load, in words a person can act on. */
internal fun WeatherError.messageRes(): Int =
    when (this) {
        is WeatherError.Network -> {
            when (kind) {
                NetworkFailureKind.TIMEOUT -> R.string.weather_error_timeout
                NetworkFailureKind.OFFLINE, NetworkFailureKind.CONNECTION -> R.string.weather_error_connection
            }
        }

        is WeatherError.Http -> {
            if (isServerError) R.string.weather_error_server else R.string.weather_error_generic
        }

        is WeatherError.RateLimited -> {
            R.string.weather_error_rate_limited
        }

        is WeatherError.NotFound -> {
            R.string.weather_error_not_found
        }

        is WeatherError.Parse, is WeatherError.Unknown -> {
            R.string.weather_error_generic
        }
    }

/**
 * No place yet: the welcome block on the sheet, with "Search for a place" as its one filled action (SCREENS.md §1.4).
 *
 * @param searchFocus lets the screen return focus to the button when search closes.
 * @param location the optional "Use my location" under it, composed only while this block is shown.
 */
@Composable
internal fun WelcomeBlock(
    onSearch: () -> Unit,
    showMascot: Boolean,
    modifier: Modifier = Modifier,
    searchFocus: FocusRequester = remember { FocusRequester() },
    location: @Composable () -> Unit = {},
) {
    val mascotProgress = rememberSkwirlMascotEntrance(showMascot)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(SkwirlTheme.spacing.space8)
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = SkwirlTheme.sizes.errorMaxWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showMascot) {
            SkwirlMascot(
                pose = MascotPose.WELCOME,
                height = SkwirlTheme.sizes.mascotState,
                progress = mascotProgress,
                modifier = Modifier.padding(bottom = SkwirlTheme.spacing.space4),
            )
        }
        Text(
            text = stringResource(R.string.weather_welcome_title),
            style = SkwirlTheme.typography.headlineSmall,
            color = SkwirlTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(SkwirlTheme.spacing.space2))
        Text(
            text = stringResource(R.string.weather_welcome_message),
            style = SkwirlTheme.typography.bodyLarge,
            color = SkwirlTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(SkwirlTheme.spacing.space6))
        Button(
            onClick = onSearch,
            modifier = Modifier.focusRequester(searchFocus).skwirlFocusRing(SkwirlTheme.colorScheme.primary),
        ) {
            Icon(
                painter = painterResource(R.drawable.weather_ic_search),
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.weather_search_for_place), style = SkwirlTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(SkwirlTheme.spacing.space2))
        location()
    }
}

/** A decorative 48 dp outline glyph in a 96 dp `tile` circle for error and offline messages. */
@Composable
internal fun StateIllustration(
    icon: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.size(SkwirlTheme.sizes.illustration).background(SkwirlTheme.colors.tile, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(SkwirlTheme.sizes.iconIllustration),
            tint = SkwirlTheme.colorScheme.onSurfaceVariant,
        )
    }
}
