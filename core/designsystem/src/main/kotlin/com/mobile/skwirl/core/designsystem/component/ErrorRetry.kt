package com.mobile.skwirl.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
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
 * Full-area error when there is nothing else to show: what failed, why in plain words, and Retry. The title is a
 * heading announced politely. The caller provides vertical scrolling so large text stays reachable.
 *
 * @param retryDescription spoken label when "Retry" alone is ambiguous, e.g. "Retry loading forecast".
 */
@Composable
fun ErrorRetry(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryDescription: String? = null,
    secondaryAction: SkwirlAction? = null,
) {
    val retry = SkwirlAction(stringResource(R.string.ds_action_retry), onRetry, retryDescription)
    val primary = SkwirlTheme.colorScheme.primary
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                // Centred column, at most the single-column width on wide windows.
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = SkwirlTheme.sizes.contentMaxWidth)
                .fillMaxWidth()
                .padding(SkwirlTheme.spacing.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
    ) {
        Icon(
            painter = painterResource(SkwirlIcons.Error),
            contentDescription = null,
            modifier = Modifier.size(SkwirlTheme.sizes.iconHero),
            tint = SkwirlTheme.colorScheme.onSurfaceVariant,
        )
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
        Text(
            text = message,
            style = SkwirlTheme.typography.bodyLarge,
            color = SkwirlTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = retry.onClick,
            modifier = Modifier.skwirlFocusRing(primary).actionSemantics(retry),
        ) {
            Text(text = retry.label)
        }
        if (secondaryAction != null) {
            TextButton(
                onClick = secondaryAction.onClick,
                modifier = Modifier.skwirlFocusRing(primary).actionSemantics(secondaryAction),
                enabled = secondaryAction.enabled,
            ) {
                Text(text = secondaryAction.label, textAlign = TextAlign.Center)
            }
        }
    }
}
