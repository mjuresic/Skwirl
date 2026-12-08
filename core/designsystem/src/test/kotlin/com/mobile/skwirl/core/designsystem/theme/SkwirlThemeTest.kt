package com.mobile.skwirl.core.designsystem.theme

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SkwirlThemeTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun exposesTokensAndTheFixedPaletteForEachMode() {
        lateinit var light: Snapshot
        lateinit var dark: Snapshot
        rule.setContent {
            SkwirlTheme(darkTheme = false) { light = snapshot() }
            SkwirlTheme(darkTheme = true) { dark = snapshot() }
        }
        rule.waitForIdle()

        // Dynamic colour is off: the scheme is the token palette whatever the wallpaper is.
        assertEquals(LightColorScheme.primary, light.primary)
        assertEquals(DarkColorScheme.primary, dark.primary)
        assertEquals(DarkSkwirlColors, dark.colors)
        assertEquals(16.dp, light.margin)
        assertEquals(112.sp, light.heroSize)
        assertEquals(light.heroSize, light.heroRole)
    }

    @Test
    fun reduceMotionParameterIsTheTestSeam() {
        var reduced = false
        rule.setContent {
            SkwirlTheme(reduceMotion = true) { reduced = SkwirlTheme.motion.reduced }
        }
        rule.waitForIdle()

        assertTrue(reduced)
    }

    @Test
    fun followsTheSystemAnimatorScaleWhileComposed() {
        var reduced: Boolean? = null
        lateinit var resolver: ContentResolver
        setAnimatorScale(0f)
        rule.setContent {
            resolver = LocalContext.current.contentResolver
            SkwirlTheme { reduced = SkwirlTheme.motion.reduced }
        }
        rule.waitForIdle()
        assertTrue(reduced == true)

        setAnimatorScale(1f)
        resolver.notifyChange(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), null)
        rule.waitForIdle()

        assertFalse(reduced == true)
    }

    private fun setAnimatorScale(scale: Float) {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
    }

    private data class Snapshot(
        val primary: androidx.compose.ui.graphics.Color,
        val colors: SkwirlColors,
        val margin: androidx.compose.ui.unit.Dp,
        val heroSize: androidx.compose.ui.unit.TextUnit,
        val heroRole: androidx.compose.ui.unit.TextUnit,
    )

    @androidx.compose.runtime.Composable
    private fun snapshot() =
        Snapshot(
            primary = SkwirlTheme.colorScheme.primary,
            colors = SkwirlTheme.colors,
            margin = SkwirlTheme.spacing.space4,
            heroSize = SkwirlTheme.typography.displayLarge.fontSize,
            heroRole = SkwirlTheme.textStyles.heroNumeral.fontSize,
        )
}
