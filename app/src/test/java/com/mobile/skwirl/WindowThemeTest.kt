package com.mobile.skwirl

import android.content.Context
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The XML window theme paints the first frame, so it must already be the Compose background in both modes. */
@RunWith(RobolectricTestRunner::class)
class WindowThemeTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    @Config(qualifiers = "notnight")
    fun lightWindowBackgroundIsTheLightThemeBackground() = assertWindowMatchesTheme()

    @Test
    @Config(qualifiers = "night")
    fun darkWindowBackgroundIsTheDarkThemeBackground() = assertWindowMatchesTheme()

    private fun assertWindowMatchesTheme() {
        var background = Color.Unspecified
        rule.setContent { SkwirlTheme { background = MaterialTheme.colorScheme.background } }
        rule.waitForIdle()

        val context = ContextThemeWrapper(ApplicationProvider.getApplicationContext<Context>(), R.style.Theme_Skwirl)
        val value = TypedValue()
        context.theme.resolveAttribute(android.R.attr.windowBackground, value, true)

        assertEquals(background.toArgb(), value.data)
    }
}
