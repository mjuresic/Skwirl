package com.mobile.skwirl.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

/**
 * A section title marked as a heading, with an optional [action] (e.g. "View as list") that wraps to its own line
 * when it does not fit beside the title.
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = SkwirlTheme.typography.titleMedium,
            color = SkwirlTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        action?.invoke()
    }
}
