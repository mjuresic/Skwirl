package com.mobile.skwirl

import android.content.Context
import android.graphics.drawable.AdaptiveIconDrawable
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

/**
 * D-005 / V-001 / V-002: the platform splash shows the mascot scene on a vivid sky with the wordmark in each theme.
 * The window behind it keeps the first frame's colour, so the exit fade never flashes.
 */
@RunWith(RobolectricTestRunner::class)
class SplashScreenTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val theme get() = ContextThemeWrapper(context, R.style.Theme_Skwirl).theme

    @Test
    @Config(qualifiers = "notnight")
    fun lightSplashUsesTheDaySkyOverTheFirstFrameColour() = assertSplashColours()

    @Test
    @Config(qualifiers = "night")
    fun darkSplashUsesTheNightSkyOverTheFirstFrameColour() = assertSplashColours()

    @Test
    fun splashBrandingIsTheWordmark() {
        val value = TypedValue()
        assertTrue(theme.resolveAttribute(android.R.attr.windowSplashScreenBrandingImage, value, true))
        assertEquals(R.drawable.splash_wordmark, value.resourceId)

        val wordmark = checkNotNull(context.getDrawable(R.drawable.splash_wordmark))
        val density = context.resources.displayMetrics.density
        assertEquals((BRANDING_WIDTH_DP * density).roundToInt(), wordmark.intrinsicWidth)
        assertEquals((BRANDING_HEIGHT_DP * density).roundToInt(), wordmark.intrinsicHeight)
    }

    @Test
    fun splashIconIsTheMascotOnTheFullSplashCanvas() {
        val value = TypedValue()
        assertTrue(theme.resolveAttribute(android.R.attr.windowSplashScreenAnimatedIcon, value, true))
        assertEquals(R.drawable.splash_icon, value.resourceId)

        val icon = checkNotNull(context.getDrawable(R.drawable.splash_icon))
        val expectedPx = (ICON_CANVAS_DP * context.resources.displayMetrics.density).roundToInt()
        assertEquals(expectedPx, icon.intrinsicWidth)
        assertEquals(expectedPx, icon.intrinsicHeight)
    }

    @Test
    fun launcherIconsAreAdaptiveWithAThemedLayer() {
        listOf(R.mipmap.ic_launcher, R.mipmap.ic_launcher_round).forEach { id ->
            val icon = context.getDrawable(id)
            assertTrue("$id is adaptive", icon is AdaptiveIconDrawable)
            icon as AdaptiveIconDrawable
            assertNotNull(icon.background)
            assertNotNull(icon.foreground)
            assertNotNull("$id has a monochrome (themed icon) layer", icon.monochrome)
        }
    }

    private fun assertSplashColours() {
        val splash = TypedValue()
        val window = TypedValue()
        assertTrue(theme.resolveAttribute(android.R.attr.windowSplashScreenBackground, splash, true))
        assertTrue(theme.resolveAttribute(android.R.attr.windowBackground, window, true))
        assertEquals(context.getColor(R.color.splash_background), splash.data)
        assertEquals(context.getColor(R.color.window_background), window.data)
    }

    private companion object {
        // A splash without an icon background: 288 dp canvas, the mascot's sky disc fills its 192 dp safe circle.
        const val ICON_CANVAS_DP = 288

        // The platform's branding slot at the bottom of the splash.
        const val BRANDING_WIDTH_DP = 200
        const val BRANDING_HEIGHT_DP = 80
    }
}
