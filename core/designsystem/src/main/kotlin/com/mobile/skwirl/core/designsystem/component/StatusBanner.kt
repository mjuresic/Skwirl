package com.mobile.skwirl.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.R
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.isLargeFont

/** [NOTICE] for stale and offline data, [FAILURE] for a failed refresh. Hazard colours are never used here. */
enum class BannerTone { NOTICE, FAILURE }

/** Disabled actions keep ≥ 3:1 against every banner container (lowest: dark error container, 3.28:1). */
private const val DISABLED_ACTION_ALPHA = 0.6f

/**
 * Whether the action sits at the end of the title row (VISUAL_DIRECTION.md §5): on windows at least 360 dp wide, unless
 * the font is large or the banner itself is too narrow for the title and the action side by side.
 */
internal fun bannerActionInline(
    windowWidth: Dp,
    bannerWidth: Dp,
    largeFont: Boolean,
): Boolean = !largeFont && windowWidth >= BannerInlineWindowWidth && bannerWidth >= BannerInlineMinWidth

private val BannerInlineWindowWidth = 360.dp
private val BannerInlineMinWidth = 280.dp

/**
 * A data status banner (VISUAL_DIRECTION.md §5): a solid container with 16 dp corners and padding, an icon, a title,
 * a detail line and one action. On windows at least 360 dp wide the action sits at the end of the title row; at large
 * font sizes (or in a very narrow banner) it goes below the text, end-aligned, 8 dp under it. On the atmosphere it stays
 * solid. A disabled action that explains itself (a [SkwirlAction.stateDescription]) keeps full contrast.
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
    val largeFont = isLargeFont()
    val density = LocalDensity.current
    val windowWidth =
        with(density) {
            LocalWindowInfo.current.containerSize.width
                .toDp()
        }
    val spacing = SkwirlTheme.spacing
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = container,
        contentColor = content,
        shape = SkwirlTheme.shapes.large,
    ) {
        BoxWithConstraints {
            if (bannerActionInline(windowWidth, maxWidth, largeFont)) {
                // The 48 dp action is lifted so its label centres on the title line instead of pushing the detail down.
                val titleLine =
                    with(density) {
                        SkwirlTheme.typography.titleMedium.lineHeight
                            .toDp()
                    }
                val lift = (SkwirlTheme.sizes.minTouchTarget - titleLine) / 2
                Row(modifier = Modifier.padding(spacing.space4), verticalAlignment = Alignment.Top) {
                    BannerText(title, detail, iconRes, Modifier.weight(1f))
                    Spacer(Modifier.width(spacing.space2))
                    BannerAction(action, content, Modifier.offset(y = -lift))
                }
            } else {
                // The action's 48 dp target has 4 dp above its 40 dp pill; 4 more make the 8 dp gap, and its lower
                // inset stands in for most of the bottom padding.
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = spacing.space4, top = spacing.space4, end = spacing.space4, bottom = spacing.space1),
                ) {
                    BannerText(title, detail, iconRes)
                    Spacer(Modifier.height(spacing.space1))
                    BannerAction(action, content, Modifier.align(Alignment.End))
                }
            }
        }
    }
}

@Composable
private fun BannerText(
    title: String,
    detail: String,
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3)) {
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
}

@Composable
private fun BannerAction(
    action: SkwirlAction,
    content: Color,
    modifier: Modifier = Modifier,
) {
    val disabled = if (action.stateDescription != null) content else content.copy(alpha = DISABLED_ACTION_ALPHA)
    TextButton(
        onClick = action.onClick,
        modifier = modifier.skwirlFocusRing(content).actionSemantics(action),
        enabled = action.enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = content, disabledContentColor = disabled),
    ) {
        Text(text = action.label, style = SkwirlTheme.typography.labelLarge)
    }
}

/**
 * "Out of date" banner: the data age and its absolute time, with a Refresh action.
 *
 * @param ageText relative age, e.g. "2 h ago".
 * @param timeText absolute retrieval time in the place's time zone, e.g. "12:10".
 * @param refreshing disables the action and labels it "Refreshing…" (full contrast, also spoken as its state); the banner
 *   stays until the result.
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
                label = if (refreshing) refreshingText else stringResource(R.string.ds_action_refresh),
                onClick = onRefresh,
                contentDescription = stringResource(R.string.ds_action_refresh_description),
                enabled = !refreshing,
                stateDescription = refreshingText.takeIf { refreshing },
            ),
        modifier = modifier,
    )
}
