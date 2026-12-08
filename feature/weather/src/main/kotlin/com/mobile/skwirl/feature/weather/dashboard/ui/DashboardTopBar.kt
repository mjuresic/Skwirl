package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState

/** Test tag of the pinned app bar. */
internal const val TOP_BAR_TAG = "dashboardTopBar"

/**
 * The app bar, pinned over the scrolling page and the status bar (VISUAL_DIRECTION.md §3.3): the place as a heading and
 * the Refresh action. At scroll 0 it is transparent over the atmosphere with `heroOn` content. Once the page scrolls, it
 * turns solid `surfaceContainer` with `onSurface` content (`motionStandard`, instant under reduced motion), so nothing
 * scrolls under the clock or the title unprotected. In both states the ink follows the theme (dark in light, light in
 * dark), so the theme-driven status-bar icons stay legible. While refreshing, a 2 dp indeterminate line runs along its
 * bottom edge; it is decorative for accessibility services.
 */
@Composable
internal fun DashboardTopBar(
    placeName: String?,
    content: WeatherUiState.Content?,
    scrolled: Boolean,
    width: WidthClass,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = SkwirlTheme.motion
    val colors = SkwirlTheme.colors
    val scheme = SkwirlTheme.colorScheme
    val solid by animateFloatAsState(if (scrolled) 1f else 0f, motion.standard(), label = "topBarSolid")
    val container = scheme.surfaceContainer
    val ink = lerp(colors.heroOn, scheme.onSurface, solid)
    val inkDisabled = lerp(colors.heroOnVariant, scheme.onSurfaceVariant, solid)
    Column(
        modifier =
            modifier
                .testTag(TOP_BAR_TAG)
                .fillMaxWidth()
                .drawBehind { if (solid > 0f) drawRect(container, alpha = solid) }
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        Row(
            modifier =
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = contentMaxWidth(width))
                    .fillMaxWidth()
                    .padding(horizontal = margin(width))
                    .heightIn(min = DashboardDimens.TopBar),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = placeName ?: stringResource(R.string.weather_home_title),
                style = SkwirlTheme.typography.headlineSmall,
                color = ink,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (content != null) RefreshButton(content.isRefreshing, ink, inkDisabled, onRefresh)
        }
        // No semantics: Material's progress indicator widens its accessibility bounds to about 22 dp, so this node
        // would lie over the bottom of the Refresh button and cut its accessible target below 48 dp. The state is
        // already spoken: the button says "Refreshing…", and so do the banner's busy action or the status line.
        Box(
            Modifier
                .fillMaxWidth()
                .height(DashboardDimens.RefreshLine)
                .clearAndSetSemantics {},
        ) {
            if (content?.isRefreshing == true) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(DashboardDimens.RefreshLine),
                    color = colors.heroAccent,
                    trackColor = Color.Transparent,
                )
            }
        }
    }
}

@Composable
private fun RefreshButton(
    refreshing: Boolean,
    ink: Color,
    inkDisabled: Color,
    onRefresh: () -> Unit,
) {
    val refreshingText = stringResource(R.string.weather_refreshing)
    IconButton(
        onClick = onRefresh,
        enabled = !refreshing,
        colors = IconButtonDefaults.iconButtonColors(contentColor = ink, disabledContentColor = inkDisabled),
        modifier =
            Modifier
                .skwirlFocusRing(SkwirlTheme.colors.heroAccent)
                .semantics { if (refreshing) stateDescription = refreshingText },
    ) {
        Icon(painter = painterResource(R.drawable.weather_ic_refresh), contentDescription = stringResource(R.string.weather_refresh))
    }
}
