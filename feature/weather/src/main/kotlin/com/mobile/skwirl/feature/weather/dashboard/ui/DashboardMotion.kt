package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

/** Number of entrance groups: hero, hourly, then days and details (MOTION.md §2). */
private const val ENTRANCE_GROUPS = 3

/** Progress of entrance group [index] at [elapsedMillis] (MOTION.md §2): `motionEnter` each, 50 ms apart. */
internal fun entranceProgress(
    index: Int,
    elapsedMillis: Float,
    enterMillis: Int,
): Float {
    if (enterMillis <= 0) return 1f
    return ((elapsedMillis - index * ENTRANCE_STAGGER_MILLIS) / enterMillis).coerceIn(0f, 1f)
}

/**
 * The one-off arrival of a forecast after the loading skeleton (MOTION.md §2): hero, hourly and the rest rise 12 dp and
 * fade in, 50 ms apart. Content that comes straight from the cache, a refresh, or reduced motion shows at rest at once.
 * Read only in `graphicsLayer`, so it never recomposes.
 */
@Stable
internal class DashboardEntrance(
    val elapsed: Animatable<Float, AnimationVector1D>,
    private val enterMillis: Int,
) {
    fun progress(index: Int): Float = EnterEasing.transform(entranceProgress(index, elapsed.value, enterMillis))
}

private class PhaseMemory {
    var last: Any? = null
}

@Composable
internal fun rememberDashboardEntrance(state: WeatherUiState): DashboardEntrance {
    val motion = SkwirlTheme.motion
    val total = (motion.enterMillis + ENTRANCE_STAGGER_MILLIS * (ENTRANCE_GROUPS - 1)).toFloat()
    val memory = remember { PhaseMemory() }
    val phase = entrancePhase(state)
    val entrance =
        remember(phase, motion.reduced) {
            val arrivedAfterLoading = state is WeatherUiState.Content && memory.last == LOADING
            memory.last = if (state is WeatherUiState.Loading) LOADING else phase
            val start = if (arrivedAfterLoading && !motion.reduced) 0f else total
            DashboardEntrance(Animatable(start), motion.enterMillis)
        }
    LaunchedEffect(entrance) {
        if (entrance.elapsed.value < total) {
            entrance.elapsed.animateTo(total, tween(durationMillis = total.toInt(), easing = LinearEasing))
        }
    }
    return entrance
}

private const val LOADING = "loading"

private fun entrancePhase(state: WeatherUiState): Any =
    when (state) {
        is WeatherUiState.Content -> state.place
        is WeatherUiState.Loading -> LOADING
        is WeatherUiState.Error -> "error"
        WeatherUiState.NoPlace -> "empty"
    }

/** Lays [content] out at rest and moves it only in the draw layer while [entrance] runs. */
@Composable
internal fun EntranceGroup(
    entrance: DashboardEntrance,
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            modifier.graphicsLayer {
                val progress = entrance.progress(index)
                alpha = progress
                translationY = (1f - progress) * DashboardDimens.RiseOffset.toPx()
            },
    ) { content() }
}

/**
 * Pull-to-refresh indicator (MOTION.md §5): an acorn that drops in and straightens from −25° as the pull reaches the
 * threshold, with one haptic tick there. It hides once refreshing starts; the progress line under the app bar and
 * "Refreshing…" take over, so there are never two indicators. No tilt under reduced motion.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AcornIndicator(
    state: PullToRefreshState,
    refreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduced = SkwirlTheme.motion.reduced
    val haptics = LocalHapticFeedback.current
    val isRefreshing = rememberUpdatedState(refreshing)
    LaunchedEffect(state) {
        snapshotFlow { state.distanceFraction >= 1f }
            .distinctUntilChanged()
            .filter { it && !isRefreshing.value }
            .collect { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
    }
    Box(
        modifier =
            modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .graphicsLayer {
                    val pull = state.distanceFraction
                    val settled = pull.coerceIn(0f, 1f)
                    alpha = if (isRefreshing.value) 0f else settled
                    translationY = pull.coerceIn(0f, MAX_PULL) * DashboardDimens.IndicatorTravel.toPx() - size.height
                    rotationZ = if (reduced) 0f else ACORN_TILT * (1f - settled)
                }.size(DashboardDimens.IndicatorSize)
                .background(SkwirlTheme.colors.sheet, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.weather_ic_acorn),
            contentDescription = null,
            tint = SkwirlTheme.colorScheme.primary,
            modifier = Modifier.size(SkwirlTheme.sizes.iconControl),
        )
    }
}
