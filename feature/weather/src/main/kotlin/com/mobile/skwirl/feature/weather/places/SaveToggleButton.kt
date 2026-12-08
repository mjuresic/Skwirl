package com.mobile.skwirl.feature.weather.places

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.R

internal const val SAVE_TOGGLE_TAG = "saveToggle"

private const val ICON_SCALE_FROM = 0.6f

/**
 * The app bar's save control (SCREENS.md §1.3): a 48 dp bookmark toggle, outline when not saved and filled when saved.
 * Spoken "Save Split" / "Remove Split from saved" with "Not saved" / "Saved" as its state. The glyph swaps with a short
 * scale and fade (`motionFast`); under reduced motion it changes at once.
 *
 * @param ink the app bar's current content colour (it follows the bar from the atmosphere to solid).
 */
@Composable
internal fun SaveToggleButton(
    name: String,
    isSaved: Boolean,
    onToggle: (Boolean) -> Unit,
    ink: Color,
    modifier: Modifier = Modifier,
) {
    val motion = SkwirlTheme.motion
    val label = stringResource(if (isSaved) R.string.places_unsave_place else R.string.places_save_place, name)
    val state = stringResource(if (isSaved) R.string.places_state_saved else R.string.places_state_not_saved)
    IconToggleButton(
        checked = isSaved,
        onCheckedChange = onToggle,
        colors = IconButtonDefaults.iconToggleButtonColors(contentColor = ink, checkedContentColor = ink),
        modifier =
            modifier
                .testTag(SAVE_TOGGLE_TAG)
                .skwirlFocusRing(SkwirlTheme.colors.heroAccent)
                .semantics {
                    contentDescription = label
                    stateDescription = state
                },
    ) {
        AnimatedContent(
            targetState = isSaved,
            transitionSpec = {
                if (motion.reduced) {
                    fadeIn(motion.fast()) togetherWith fadeOut(motion.fast())
                } else {
                    (scaleIn(motion.fast(), initialScale = ICON_SCALE_FROM) + fadeIn(motion.fast())) togetherWith fadeOut(motion.fast())
                }
            },
            label = "saveIcon",
        ) { saved ->
            Icon(
                painter = painterResource(if (saved) R.drawable.weather_ic_bookmark_filled else R.drawable.weather_ic_bookmark),
                contentDescription = null,
            )
        }
    }
}
