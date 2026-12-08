package com.mobile.skwirl.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

/**
 * A section title marked as a heading (VISUAL_DIRECTION.md §5): Fraunces `titleLarge` in `onSurface`, no divider and no
 * all-caps. An optional trailing [action] (e.g. "View as list") shares the title's baseline and wraps to its own line
 * when it does not fit beside the title.
 *
 * Spacing belongs to the screen: 32 dp above (from the previous section) and 12 dp below.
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
    ) {
        Text(
            text = title,
            style = SkwirlTheme.typography.titleLarge,
            color = SkwirlTheme.colorScheme.onSurface,
            modifier =
                Modifier
                    .alignByBaseline()
                    .semantics { heading() },
        )
        if (action != null) {
            Box(Modifier.alignByBaseline()) { action() }
        }
    }
}
