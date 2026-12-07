package com.mobile.skwirl.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import com.mobile.skwirl.core.designsystem.theme.SkwirlSizes

private val Sizes = SkwirlSizes()

/**
 * TOKENS.md §1 focus indicator for fully rounded controls: a 3 dp outline, 2 dp outside the bounds, while the control
 * has keyboard or D-pad focus. Use `primary`, or the on-container colour on a coloured container. The offset is
 * measured from the layout bounds, so around a 40 dp Material button (48 dp layout) the vertical gap looks wider.
 */
fun Modifier.skwirlFocusRing(color: Color): Modifier = this then FocusRingElement(color)

private data class FocusRingElement(
    val color: Color,
) : ModifierNodeElement<FocusRingNode>() {
    override fun create() = FocusRingNode(color)

    override fun update(node: FocusRingNode) {
        node.color = color
        node.invalidateDraw()
    }
}

private class FocusRingNode(
    var color: Color,
) : Modifier.Node(),
    FocusEventModifierNode,
    DrawModifierNode {
    private var focused = false

    override fun onFocusEvent(focusState: FocusState) {
        if (focused != focusState.hasFocus) {
            focused = focusState.hasFocus
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!focused) return
        val stroke = Sizes.focusRingWidth.toPx()
        val outset = Sizes.focusRingOffset.toPx() + stroke / 2
        val ringSize = Size(size.width + 2 * outset, size.height + 2 * outset)
        drawRoundRect(
            color = color,
            topLeft = Offset(-outset, -outset),
            size = ringSize,
            cornerRadius = CornerRadius(ringSize.height / 2),
            style = Stroke(stroke),
        )
    }
}
