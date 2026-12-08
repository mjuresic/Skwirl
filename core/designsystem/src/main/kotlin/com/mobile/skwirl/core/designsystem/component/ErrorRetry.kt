package com.mobile.skwirl.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.mobile.skwirl.core.designsystem.R
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

/**
 * Full-area error when there is nothing else to show (VISUAL_DIRECTION.md §5): an illustration, what failed, why in
 * plain words, a filled Retry and an optional secondary text action, centred in a column at most 360 dp wide. The title
 * is a heading announced politely. It lives on the content sheet, not on the atmosphere. The caller provides vertical
 * scrolling so large text stays reachable.
 *
 * @param retryDescription spoken label when "Retry" alone is ambiguous, e.g. "Retry loading forecast".
 * @param illustration decorative 96 dp slot; the default is a 48 dp outline error glyph in a `tile` circle until the
 *   mascot artwork exists (owner B-2).
 */
@Composable
fun ErrorRetry(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryDescription: String? = null,
    secondaryAction: SkwirlAction? = null,
    illustration: @Composable () -> Unit = { ErrorIllustration() },
) {
    val retry = SkwirlAction(stringResource(R.string.ds_action_retry), onRetry, retryDescription)
    val primary = SkwirlTheme.colorScheme.primary
    val spacing = SkwirlTheme.spacing
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(spacing.space8)
                // Centred column, at most 360 dp of text on wide windows.
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = SkwirlTheme.sizes.errorMaxWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(SkwirlTheme.sizes.illustration), contentAlignment = Alignment.Center) { illustration() }
        Spacer(Modifier.height(spacing.space4))
        Text(
            text = title,
            style = SkwirlTheme.typography.headlineSmall,
            color = SkwirlTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier =
                Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Spacer(Modifier.height(spacing.space2))
        Text(
            text = message,
            style = SkwirlTheme.typography.bodyLarge,
            color = SkwirlTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.space6))
        Button(
            onClick = retry.onClick,
            modifier = Modifier.skwirlFocusRing(primary).actionSemantics(retry),
        ) {
            Text(text = retry.label, style = SkwirlTheme.typography.labelLarge)
        }
        if (secondaryAction != null) {
            Spacer(Modifier.height(spacing.space2))
            TextButton(
                onClick = secondaryAction.onClick,
                modifier = Modifier.skwirlFocusRing(primary).actionSemantics(secondaryAction),
                enabled = secondaryAction.enabled,
            ) {
                Text(text = secondaryAction.label, style = SkwirlTheme.typography.labelLarge, textAlign = TextAlign.Center)
            }
        }
    }
}

/** The interim error illustration: a 48 dp outline glyph centred in a 96 dp `tile` circle. Decorative. */
@Composable
fun ErrorIllustration(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .size(SkwirlTheme.sizes.illustration)
                .background(SkwirlTheme.colors.tile, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(SkwirlIcons.Error),
            contentDescription = null,
            modifier = Modifier.size(SkwirlTheme.sizes.iconIllustration),
            tint = SkwirlTheme.colorScheme.onSurfaceVariant,
        )
    }
}
