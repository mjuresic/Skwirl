package com.mobile.skwirl.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.R
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

/** [NOTICE] for stale and offline data, [FAILURE] for a failed refresh. Hazard colours are never used here. */
enum class BannerTone { NOTICE, FAILURE }

/**
 * A data status banner with one action below the text.
 *
 * Only [title] is a polite live region, so a ticking age in [detail] is not announced again. Show one banner at a time.
 */
@Composable
fun StatusBanner(
    title: String,
    detail: String,
    @DrawableRes iconRes: Int,
    action: SkwirlAction,
    modifier: Modifier = Modifier,
    tone: BannerTone = BannerTone.NOTICE,
) {
    val scheme = SkwirlTheme.colorScheme
    val container = if (tone == BannerTone.FAILURE) scheme.errorContainer else scheme.secondaryContainer
    val content = if (tone == BannerTone.FAILURE) scheme.onErrorContainer else scheme.onSecondaryContainer
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = container,
        contentColor = content,
        shape = SkwirlTheme.shapes.medium,
    ) {
        Column(
            modifier =
                Modifier.padding(
                    start = SkwirlTheme.spacing.space4,
                    top = SkwirlTheme.spacing.space4,
                    end = SkwirlTheme.spacing.space4,
                    bottom = SkwirlTheme.spacing.space2,
                ),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3)) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(SkwirlTheme.sizes.iconControl),
                )
                Column {
                    Text(
                        text = title,
                        style = SkwirlTheme.typography.titleMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Text(text = detail, style = SkwirlTheme.typography.bodyMedium)
                }
            }
            TextButton(
                onClick = action.onClick,
                modifier =
                    Modifier
                        .align(Alignment.End)
                        .skwirlFocusRing(content)
                        .actionSemantics(action),
                enabled = action.enabled,
                colors = ButtonDefaults.textButtonColors(contentColor = content),
            ) {
                Text(text = action.label)
            }
        }
    }
}

/**
 * "Out of date" banner: the data age and its absolute time, with a Refresh action.
 *
 * @param ageText relative age, e.g. "2 h ago".
 * @param timeText absolute retrieval time in the place's time zone, e.g. "12:10".
 * @param refreshing disables the action, with the state spoken as "Refreshing…"; the banner stays until the result.
 */
@Composable
fun StaleBanner(
    ageText: String,
    timeText: String,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    refreshing: Boolean = false,
) {
    val refreshingText = stringResource(R.string.ds_state_refreshing)
    StatusBanner(
        title = stringResource(R.string.ds_stale_title),
        detail = stringResource(R.string.ds_stale_detail, ageText, timeText),
        iconRes = SkwirlIcons.Clock,
        action =
            SkwirlAction(
                label = stringResource(R.string.ds_action_refresh),
                onClick = onRefresh,
                contentDescription = stringResource(R.string.ds_action_refresh_description),
                enabled = !refreshing,
                stateDescription = refreshingText.takeIf { refreshing },
            ),
        modifier = modifier,
    )
}
