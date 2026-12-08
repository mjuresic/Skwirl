package com.mobile.skwirl.feature.weather.search.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.dashboard.ui.widthClass
import com.mobile.skwirl.feature.weather.location.CurrentLocationControls
import com.mobile.skwirl.feature.weather.location.CurrentLocationState
import com.mobile.skwirl.feature.weather.search.PlaceSearchUiState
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
 * Opt-in PNG capture of city search for visual review on the JVM (no emulator), like `DashboardCaptureTest`:
 * `./gradlew :feature:weather:testDebugUnitTest --tests '*SearchCaptureTest*' -Pskwirl.captureDir=<absolute dir> --rerun`.
 * Skipped without the property, so it never runs in `qualityCheck`. Robolectric native graphics, API 33, reduced motion.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1100dp-h2000dp-xhdpi")
class SearchCaptureTest {
    @get:Rule
    val rule = createComposeRule()

    private val outDir: String? = System.getProperty("skwirl.captureDir")

    private data class Shot(
        val name: String,
        val state: PlaceSearchUiState,
        val dark: Boolean = false,
        val fontScale: Float = 1f,
        val width: Dp = 393.dp,
        val height: Dp = 852.dp,
        val focused: Boolean = false,
        val location: CurrentLocationState? = CurrentLocationState.IDLE,
    )

    @Before
    fun requireCaptureDir() {
        assumeTrue("set -Pskwirl.captureDir to capture", outDir != null)
    }

    @Test
    fun captureSearch() {
        val s = SearchSamples
        val shots =
            listOf(
                Shot("search-idle-light", s.idle, focused = true),
                Shot("search-idle-dark", s.idle, dark = true),
                Shot("search-recent-light", s.recent),
                Shot("search-recent-dark", s.recent, dark = true),
                Shot("search-loading-previous-light", s.loadingWithPrevious, focused = true),
                Shot("search-loading-previous-dark", s.loadingWithPrevious, dark = true),
                Shot("search-results-light", s.results),
                Shot("search-results-dark", s.results, dark = true),
                Shot("search-empty-light", s.empty),
                Shot("search-empty-dark", s.empty, dark = true),
                Shot("search-offline-light", s.offline),
                Shot("search-offline-dark", s.offline, dark = true),
                Shot("search-error-light", s.error),
                Shot("search-ratelimited-dark", s.rateLimited, dark = true),
                Shot("search-results-font200-light", s.results, fontScale = 2f, width = 360.dp, height = 1400.dp),
                Shot("search-offline-font200-dark", s.offline, dark = true, fontScale = 2f, width = 360.dp, height = 1400.dp),
                Shot("search-results-expanded-light", s.results, width = 1040.dp, height = 800.dp),
                Shot("search-recent-medium-dark", s.recent, dark = true, width = 700.dp, height = 1000.dp),
            ) + locationShots()
        var current by mutableStateOf(shots.first())
        rule.setContent {
            val shot = current
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, shot.fontScale)) {
                SkwirlTheme(darkTheme = shot.dark, reduceMotion = true) {
                    Box(Modifier.testTag(TAG).size(shot.width, shot.height)) {
                        key(shot.name) {
                            PlaceSearch(
                                state = shot.state,
                                query = rememberTextFieldState(shot.state.query),
                                actions = PlaceSearchActions({}, {}, {}, {}),
                                width = widthClass(shot.width, 600.dp, 840.dp),
                                focusField = shot.focused,
                                location = shot.location?.let { CurrentLocationControls(it, {}, {}, {}, {}, {}) },
                            )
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
            val height = (shot.height.value * rule.density.density).roundToInt().coerceAtMost(bitmap.height)
            val cropped = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, height)
            File(dir, "${shot.name}.png").outputStream().use { cropped.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun locationShots(): List<Shot> {
        val s = SearchSamples
        return listOf(
            Shot("location-rationale-light", s.recent, location = CurrentLocationState.RATIONALE),
            Shot("location-locating-light", s.recent, location = CurrentLocationState.LOCATING),
            Shot("location-denied-light", s.recent, location = CurrentLocationState.DENIED),
            Shot("location-blocked-dark", s.recent, dark = true, location = CurrentLocationState.PERMANENTLY_DENIED),
            Shot("location-off-light", s.idle, location = CurrentLocationState.DISABLED),
            Shot("location-timeout-dark", s.idle, dark = true, location = CurrentLocationState.TIMED_OUT),
            Shot(
                "location-rationale-font200-light",
                s.recent,
                fontScale = 2f,
                width = 360.dp,
                height = 1400.dp,
                location = CurrentLocationState.RATIONALE,
            ),
        )
    }

    private companion object {
        const val TAG = "shot"
    }
}
