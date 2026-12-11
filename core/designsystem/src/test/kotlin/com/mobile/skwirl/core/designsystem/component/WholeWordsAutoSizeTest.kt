package com.mobile.skwirl.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A title beside actions at 200 % text: words stay whole, and the size drops only when a word cannot fit. */
@RunWith(RobolectricTestRunner::class)
class WholeWordsAutoSizeTest {
    @get:Rule
    val rule = createComposeRule()

    private fun layout(
        text: String,
        width: Int,
    ): TextLayoutResult {
        var result: TextLayoutResult? = null
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                Box(Modifier.width(width.dp)) {
                    Text(
                        text = text,
                        fontSize = 24.sp,
                        autoSize = WholeWordsAutoSize(max = 24.sp, min = 16.sp),
                        onTextLayout = { result = it },
                    )
                }
            }
        }
        rule.waitForIdle()
        return checkNotNull(result)
    }

    @Test
    fun aWordWiderThanTheLineShrinksToFitWhole() {
        val result = layout("Zadar", width = 80)
        assertEquals(1, result.lineCount)
        assertTrue("shrunk: ${result.layoutInput.style.fontSize}", result.layoutInput.style.fontSize < 24.sp)
    }

    @Test
    fun wordsThatFitKeepTheirSizeAndWrapBetweenWords() {
        val result = layout("Novi Grad", width = 120)
        assertEquals(24.sp, result.layoutInput.style.fontSize)
        assertEquals(2, result.lineCount)
        assertEquals("Novi ", result.layoutInput.text.substring(0, result.getLineEnd(0)))
    }
}
