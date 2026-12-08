package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The previous results stay readable while they are dimmed (WCAG 1.4.3 / 1.4.11, the on-device ATF failure of W-011):
 * the whole row is drawn at [STALE_RESULTS_ALPHA] over `sheet`, so its text must keep 4.5:1 and its glyph 3:1 against
 * what is actually behind it, in both themes. Same formula as docs/design/contrast.py (WCAG relative luminance).
 */
@RunWith(RobolectricTestRunner::class)
class SearchContrastTest {
    @get:Rule
    val rule = createComposeRule()

    private class ContrastPair(
        val name: String,
        val foreground: Color,
        val background: Color,
        val minimum: Double,
    )

    private fun ratio(
        a: Color,
        b: Color,
    ): Double {
        val (light, dark) = listOf(a.luminance().toDouble(), b.luminance().toDouble()).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }

    private fun Color.dimmedOver(background: Color) = copy(alpha = STALE_RESULTS_ALPHA).compositeOver(background)

    @Test
    fun dimmedPreviousResultsKeepTheirContrastInBothThemes() {
        val pairs = mutableListOf<ContrastPair>()
        rule.setContent {
            listOf(false, true).forEach { dark ->
                SkwirlTheme(darkTheme = dark, reduceMotion = true) {
                    val sheet = SkwirlTheme.colors.sheet
                    val tile = SkwirlTheme.colors.tile.dimmedOver(sheet)
                    val scheme = SkwirlTheme.colorScheme
                    val theme = if (dark) "dark" else "light"
                    pairs += ContrastPair("$theme name", scheme.onSurface.dimmedOver(sheet), sheet, TEXT)
                    pairs += ContrastPair("$theme region", scheme.onSurfaceVariant.dimmedOver(sheet), sheet, TEXT)
                    pairs += ContrastPair("$theme glyph", scheme.onSurfaceVariant.dimmedOver(sheet), tile, GLYPH)
                }
            }
        }
        rule.waitForIdle()

        assertTrue(pairs.size == 6)
        pairs.forEach { pair ->
            val ratio = ratio(pair.foreground, pair.background)
            assertTrue("${pair.name}: $ratio < ${pair.minimum}", ratio >= pair.minimum)
        }
    }

    private companion object {
        // A margin over 4.5 and 3.0: anti-aliased glyph edges measure a little lower on a device.
        const val TEXT = 4.8
        const val GLYPH = 3.3
    }
}
