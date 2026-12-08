package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import com.mobile.skwirl.core.designsystem.theme.SkwirlMotion
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Place
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.mapNotNull

/**
 * Carries a place chosen in search to the Weather home, which is not composed while search covers it (one entry is shown
 * at a time). Search [deliver]s the place before it closes; the Weather home collects [deliveries] and selects each.
 * The latest delivery wins, so the dashboard always ends up on the last place the user picked.
 *
 * Every delivery is its own object, compared by identity, so a place delivered while the previous one is being taken is
 * still seen (W-011 review: a `Boolean` "pending" flag stayed `true` across both and stranded the second).
 *
 * Held in memory by the navigation host: a process death in the single frame between choosing and the Weather home
 * composing again would lose the choice (the previous place stays, as after Back).
 */
@Stable
class PlaceSelectionHandoff {
    private class Delivery(
        val place: Place,
    )

    private var pending: Delivery? by mutableStateOf(null, referentialEqualityPolicy())

    /** Hands [place] over; it replaces any place not yet taken. */
    fun deliver(place: Place) {
        pending = Delivery(place)
    }

    /** Whether a place waits to be taken. */
    val hasPending: Boolean
        get() = pending != null

    /**
     * Each delivered place, once and in order of delivery, skipping any replaced before it was taken. Collect on the
     * main thread while the Weather home is composed.
     */
    val deliveries: Flow<Place> =
        snapshotFlow { pending }
            .filterNotNull()
            .mapNotNull { delivery ->
                // A newer delivery replaced this one before it was taken: that one comes next.
                if (pending !== delivery) return@mapNotNull null
                pending = null
                delivery.place
            }
}

/** Remembers a [PlaceSelectionHandoff] for the navigation host. */
@Composable
fun rememberPlaceSelectionHandoff(): PlaceSelectionHandoff = remember { PlaceSelectionHandoff() }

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
