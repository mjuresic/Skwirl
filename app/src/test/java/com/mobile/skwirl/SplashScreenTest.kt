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

/** D-005 / V-001: the platform splash shows the official mascot on the first frame's colour in each theme. */
@RunWith(RobolectricTestRunner::class)
class SplashScreenTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val theme get() = ContextThemeWrapper(context, R.style.Theme_Skwirl).theme

    @Test
    @Config(qualifiers = "notnight")
    fun lightSplashBackgroundIsTheWindowBackground() = assertSplashMatchesWindow()

    @Test
    @Config(qualifiers = "night")
    fun darkSplashBackgroundIsTheWindowBackground() = assertSplashMatchesWindow()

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

    private fun assertSplashMatchesWindow() {
        val splash = TypedValue()
        val window = TypedValue()
        assertTrue(theme.resolveAttribute(android.R.attr.windowSplashScreenBackground, splash, true))
        assertTrue(theme.resolveAttribute(android.R.attr.windowBackground, window, true))
        assertEquals(window.data, splash.data)
        assertEquals(context.getColor(R.color.window_background), splash.data)
    }

    private companion object {
        // A splash without an icon background: 288 dp canvas, the mascot's sky disc fills its 192 dp safe circle.
        const val ICON_CANVAS_DP = 288
    }
}
