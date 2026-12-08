package com.mobile.skwirl.core.designsystem.preview

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.Atmosphere
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Opt-in visual capture of the preview samples to PNG for design review on the JVM (no emulator):
 * `./gradlew :core:designsystem:testDebugUnitTest --tests '*PreviewCaptureTest*' -Pskwirl.captureDir=<absolute dir> --rerun`.
 * Skipped when the property is absent, so it never runs in `qualityCheck`. Robolectric native graphics, API 33.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w900dp-h3000dp-xxhdpi")
class PreviewCaptureTest {
    @get:Rule
    val rule = createComposeRule()

    private val outDir: String? = System.getProperty("skwirl.captureDir")

    private data class Shot(
        val name: String,
        val dark: Boolean,
        val fontScale: Float = 1f,
        val width: Dp = 360.dp,
        val onSheet: Boolean = true,
        val content: @Composable () -> Unit,
    )

    @Before
    fun requireCaptureDir() {
        assumeTrue("set -Pskwirl.captureDir to capture", outDir != null)
    }

    @Test
    fun captureAtmospheres() {
        captureAll(
            Atmosphere.entries.flatMap { atmosphere ->
                Daypart.entries.flatMap { daypart ->
                    listOf(false, true).map { dark ->
                        val name = "atmosphere-${atmosphere.name.lowercase()}-${daypart.name.lowercase()}-${theme(dark)}"
                        Shot(name, dark, onSheet = false) { AtmosphereHeroSample(atmosphere, daypart) }
                    }
                }
            },
        )
    }

    @Test
    fun captureInContext() {
        val partly: @Composable () -> Unit = { AtmosphereInContextSample(Atmosphere.PARTLY_CLOUDY, Daypart.DAY) }
        val night: @Composable () -> Unit = { AtmosphereInContextSample(Atmosphere.CLEAR, Daypart.NIGHT) }
        captureAll(
            listOf(
                Shot("context-partlycloudy-day-light", dark = false, onSheet = false, content = partly),
                Shot("context-partlycloudy-day-dark", dark = true, onSheet = false, content = partly),
                Shot("context-clear-night-light", dark = false, onSheet = false, content = night),
                Shot("context-clear-night-dark", dark = true, onSheet = false, content = night),
                Shot("context-partlycloudy-day-light-font200", dark = false, fontScale = 2f, onSheet = false, content = partly),
                Shot("context-clear-night-dark-font200", dark = true, fontScale = 2f, onSheet = false, content = night),
                Shot("context-partlycloudy-day-light-expanded", dark = false, width = 840.dp, onSheet = false, content = partly),
            ),
        )
    }

    @Test
    fun captureComponents() {
        val samples: List<Pair<String, @Composable () -> Unit>> =
            listOf(
                "section-header" to { SectionHeaderSample() },
                "stat-tiles" to { StatTileGridSample() },
                "hazard-badges" to { HazardBadgeSample() },
                "status-banners" to { StatusBannerSample() },
                "error-retry" to { ErrorRetrySample() },
                "range-bars" to { DayRangeRowsSample() },
                "weather-icons" to { WeatherIconSample() },
                "type-specimen" to { TypeSpecimenSample() },
            )
        captureAll(
            samples.flatMap { (name, content) ->
                listOf(
                    Shot("$name-light", dark = false, content = content),
                    Shot("$name-dark", dark = true, content = content),
                    Shot("$name-light-font200", dark = false, fontScale = 2f, content = content),
                    Shot("$name-light-expanded", dark = false, width = 840.dp, content = content),
                )
            },
        )
    }

    private fun theme(dark: Boolean) = if (dark) "dark" else "light"

    private fun captureAll(shots: List<Shot>) {
        var current by mutableStateOf(shots.first())
        rule.setContent {
            val shot = current
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, shot.fontScale)) {
                SkwirlTheme(darkTheme = shot.dark, reduceMotion = true) {
                    CompositionLocalProvider(LocalContentColor provides SkwirlTheme.colorScheme.onSurface) {
                        val base = Modifier.testTag(TAG).width(shot.width)
                        if (shot.onSheet) {
                            Box(base.background(SkwirlTheme.colors.sheet).padding(SkwirlTheme.spacing.space4)) { shot.content() }
                        } else {
                            Box(base) { shot.content() }
                        }
                    }
                }
            }
        }
        val dir = File(checkNotNull(outDir)).apply { mkdirs() }
        shots.forEach { shot ->
            current = shot
            rule.waitForIdle()
            val bitmap = rule.onNodeWithTag(TAG).captureToImage().asAndroidBitmap()
            File(dir, "${shot.name}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private companion object {
        const val TAG = "shot"
    }
}
