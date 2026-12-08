package com.mobile.skwirl.feature.weather.dashboard.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import com.mobile.skwirl.feature.weather.location.CurrentLocationControls
import com.mobile.skwirl.feature.weather.location.CurrentLocationState
import com.mobile.skwirl.feature.weather.location.WelcomeLocationEntry
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.roundToInt

/**
 * Opt-in PNG capture of the Weather home for visual review on the JVM (no emulator):
 * `./gradlew :feature:weather:testDebugUnitTest --tests '*DashboardCaptureTest*' -Pskwirl.captureDir=<absolute dir> --rerun`.
 * Skipped without the property, so it never runs in `qualityCheck`. Robolectric native graphics, API 33, reduced motion.
 * Each shot is saved twice: the first phone-height screen (`-screen`) and the whole scroll (`-full`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1100dp-h7200dp-xhdpi")
class DashboardCaptureTest {
    @get:Rule
    val rule = createComposeRule()

    private val outDir: String? = System.getProperty("skwirl.captureDir")

    private data class Shot(
        val name: String,
        val state: WeatherUiState,
        val dark: Boolean = false,
        val fontScale: Float = 1f,
        val width: Dp = 393.dp,
        val screenHeight: Dp = 852.dp,
        val fullHeight: Dp = 2700.dp,
        val scroll: Dp = 0.dp,
    )

    @Before
    fun requireCaptureDir() {
        assumeTrue("set -Pskwirl.captureDir to capture", outDir != null)
    }

    @Test
    fun captureDashboard() {
        val s = DashboardSamples
        captureAll(
            listOf(
                Shot("compact-light", s.content),
                Shot("compact-dark", s.content, dark = true),
                Shot("compact-360-light", s.content, width = 360.dp),
                Shot("compact-font200-light", s.content, fontScale = 2f, width = 360.dp, fullHeight = 7000.dp),
                Shot("compact-font200-night-dark", s.night, dark = true, fontScale = 2f, width = 360.dp, fullHeight = 5500.dp),
                Shot("compact-font130-light", s.content, fontScale = 1.3f),
                Shot("night-light", s.night),
                Shot("night-dark", s.night, dark = true),
                Shot("medium-light", s.content, width = 700.dp, screenHeight = 1000.dp),
                Shot("medium-dark", s.content, dark = true, width = 700.dp, screenHeight = 1000.dp),
                Shot("expanded-light", s.content, width = 1040.dp, screenHeight = 800.dp),
                Shot("stale-light", s.stale),
                Shot("offline-dark", s.offline, dark = true),
                Shot("refreshing-light", s.refreshing),
                Shot("partial-light", s.partial),
                Shot("loading-light", s.loading),
                Shot("loading-dark", s.loading, dark = true),
                Shot("error-light", s.error),
                Shot("error-offline-dark", s.offlineError, dark = true),
                Shot("empty-light", s.empty),
                Shot("scrolled-light", s.content, fullHeight = 852.dp, scroll = 420.dp),
                Shot("scrolled-dark", s.content, dark = true, fullHeight = 852.dp, scroll = 420.dp),
                Shot("scrolled-font200-light", s.content, fontScale = 2f, width = 360.dp, fullHeight = 852.dp, scroll = 900.dp),
                Shot("refreshing-nobanner-light", s.content.copy(isRefreshing = true)),
            ),
        )
    }

    private fun captureAll(shots: List<Shot>) {
        var current by mutableStateOf(shots.first())
        rule.setContent {
            val shot = current
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, shot.fontScale)) {
                SkwirlTheme(darkTheme = shot.dark, reduceMotion = true) {
                    Box(Modifier.testTag(TAG).size(shot.width, shot.fullHeight)) {
                        val scroll = with(LocalDensity.current) { shot.scroll.roundToPx() }
                        WeatherDashboard(
                            state = shot.state,
                            onRefresh = {},
                            onRetry = {},
                            onSearch = {},
                            scrollState = key(shot.name) { rememberScrollState(scroll) },
                            // The capture window is wider than every shot; each shot is its own window.
                            width = widthClass(shot.width, 600.dp, 840.dp),
                            welcomeLocation = {
                                WelcomeLocationEntry(CurrentLocationControls(CurrentLocationState.IDLE, {}, {}, {}, {}, {}))
                            },
                        )
                    }
                }
            }
        }
        val dir = File(checkNotNull(outDir)).apply { mkdirs() }
        shots.forEach { shot ->
            current = shot
            rule.waitForIdle()
            val bitmap = rule.onNodeWithTag(TAG).captureToImage().asAndroidBitmap()
            val density = rule.density.density
            val contentBottom =
                if (shot.state is WeatherUiState.Content && shot.scroll == 0.dp) {
                    val root =
                        rule
                            .onNodeWithTag(TAG)
                            .fetchSemanticsNode()
                            .boundsInRoot.top
                    val link =
                        rule
                            .onNodeWithText("Weather data by", substring = true)
                            .fetchSemanticsNode()
                            .boundsInRoot.bottom
                    (link - root + BOTTOM_PADDING.value * density).roundToInt()
                } else {
                    (shot.screenHeight.value * density).roundToInt()
                }
            save(bitmap, contentBottom.coerceAtMost(bitmap.height), File(dir, "${shot.name}-full.png"))
            save(bitmap, (shot.screenHeight.value * density).roundToInt().coerceAtMost(bitmap.height), File(dir, "${shot.name}-screen.png"))
        }
    }

    private fun save(
        bitmap: Bitmap,
        height: Int,
        file: File,
    ) {
        val cropped = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, height)
        file.outputStream().use { cropped.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val TAG = "shot"
        val BOTTOM_PADDING = 48.dp
    }
}
