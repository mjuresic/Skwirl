package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import com.mobile.skwirl.core.designsystem.theme.SkwirlMotion
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

/**
 * The scopes the host provides for the container transform between the Weather home's place selector and the search
 * field (MOTION: "search coming in"). `null` wherever there is no shared transition (tests, previews): both screens then
 * appear with the host's own transition only.
 */
@Stable
data class SearchTransition(
    val sharedTransitionScope: SharedTransitionScope,
    val animatedVisibilityScope: AnimatedVisibilityScope,
)

private const val SEARCH_BAR_SHARED_KEY = "weather.search.bar"

/** What one side of the place selector ↔ search field transform needs; `null` when nothing is shared. */
@Stable
internal class SearchBarShared(
    val transition: SearchTransition,
    val contentState: SharedTransitionScope.SharedContentState,
    val motion: SkwirlMotion,
)

/** `null` under reduced motion or without a [transition]: the two screens then simply crossfade. */
@Composable
internal fun rememberSearchBarShared(transition: SearchTransition?): SearchBarShared? {
    val motion = SkwirlTheme.motion
    if (transition == null || motion.reduced) return null
    val contentState = with(transition.sharedTransitionScope) { rememberSharedContentState(SEARCH_BAR_SHARED_KEY) }
    return remember(transition, contentState, motion) { SearchBarShared(transition, contentState, motion) }
}

/**
 * The shared bounds of the place selector and the search field: the selector's pill grows into the field and back,
 * with the two contents crossfading, over `motionEnter` / `motionExit`. Nothing when [shared] is `null`.
 */
internal fun Modifier.searchBarSharedBounds(
    shared: SearchBarShared?,
    shape: Shape,
): Modifier {
    if (shared == null) return this
    val motion = shared.motion
    return with(shared.transition.sharedTransitionScope) {
        this@searchBarSharedBounds.sharedBounds(
            sharedContentState = shared.contentState,
            animatedVisibilityScope = shared.transition.animatedVisibilityScope,
            enter = fadeIn(motion.enter()),
            exit = fadeOut(motion.exit()),
            boundsTransform = BoundsTransform { _, _ -> motion.enter() },
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}
