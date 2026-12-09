package com.mobile.skwirl.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

private val BubbleCorner = 18.dp
private val BubbleTail = 4.dp

/**
 * The mascot's [text] in a speech bubble whose sharp bottom-end corner points at the mascot standing at the end side.
 *
 * Solid `sheet` fill with `onSurface` text, so it is legible on any atmosphere (it is not one of the `hero*` colours
 * drawn straight on the sky). Plain text for TalkBack: the remark is content, the mascot beside it is decorative.
 */
@Composable
fun MascotRemark(
    text: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(topStart = BubbleCorner, topEnd = BubbleCorner, bottomEnd = BubbleTail, bottomStart = BubbleCorner)
    Text(
        text = text,
        style = SkwirlTheme.typography.bodyMedium,
        color = SkwirlTheme.colorScheme.onSurface,
        modifier =
            modifier
                .shadow(SkwirlTheme.elevation.level2, shape, clip = false)
                .background(SkwirlTheme.colors.sheet, shape)
                .padding(horizontal = SkwirlTheme.spacing.space4, vertical = SkwirlTheme.spacing.space3),
    )
}
