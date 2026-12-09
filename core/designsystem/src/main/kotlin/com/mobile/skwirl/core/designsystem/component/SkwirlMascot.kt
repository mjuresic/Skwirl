package com.mobile.skwirl.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.R
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.isLargeFont

private val CompactMascotHeight = 480.dp

/** Leave short viewports and large-text layouts to the message and actions. */
@Composable
@ReadOnlyComposable
fun hasSkwirlMascotRoom(availableHeight: Dp): Boolean = !isLargeFont() && availableHeight >= CompactMascotHeight

/**
 * One entrance per composition of the arrival. Remember above a lazy item so recycling it cannot restart the entrance.
 * If the layout hides the mark or reduced motion is enabled, settle immediately and stay settled when it reappears.
 */
@Composable
fun rememberSkwirlMascotEntrance(visible: Boolean): () -> Float {
    val motion = SkwirlTheme.motion
    val settleImmediately = !visible || motion.reduced
    val progress = remember { Animatable(if (settleImmediately) 1f else 0f) }
    LaunchedEffect(settleImmediately) {
        if (settleImmediately) {
            progress.snapTo(1f)
        } else if (progress.value < 1f) {
            progress.animateTo(1f, motion.enter())
        }
    }
    return remember(settleImmediately, progress) {
        { if (settleImmediately) 1f else progress.value }
    }
}

/** Original D-005 illustration. The [progress] read affects only the draw layer, under a fixed layout footprint. */
@Composable
fun SkwirlMascot(
    size: Dp,
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val rise = SkwirlTheme.spacing.space2
    Icon(
        painter = painterResource(R.drawable.ds_ic_skwirl_mascot),
        contentDescription = null,
        modifier =
            modifier.size(size).graphicsLayer {
                val frame = progress()
                alpha = frame
                translationY = (1f - frame) * rise.toPx()
            },
        tint = SkwirlTheme.colorScheme.primary,
    )
}
