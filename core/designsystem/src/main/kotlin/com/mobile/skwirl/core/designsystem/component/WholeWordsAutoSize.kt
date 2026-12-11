package com.mobile.skwirl.core.designsystem.component

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Keeps words whole in a title that shares its row with actions. The text stays at [max] and wraps between words; only
 * when a single word is wider than the line (a place name at 200 % text) does it step down, by 1 sp and no further than
 * needed, so "Zadar" never becomes "Zada" + "r". At [min] it stops and wraps as usual.
 */
@Immutable
data class WholeWordsAutoSize(
    private val max: TextUnit,
    private val min: TextUnit,
) : TextAutoSize {
    init {
        require(max.isSp && min.isSp && min.value <= max.value) { "Sizes must be in sp, min ≤ max" }
    }

    override fun TextAutoSizeLayoutScope.getFontSize(
        constraints: Constraints,
        text: AnnotatedString,
    ): TextUnit {
        var size = max.value
        while (size > min.value) {
            if (!performLayout(constraints, text, size.sp).splitsAWord(text)) return size.sp
            size -= 1f
        }
        return min
    }
}

private fun TextLayoutResult.splitsAWord(text: AnnotatedString): Boolean =
    (0 until lineCount - 1).any { line ->
        val end = getLineEnd(line)
        end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
    }
