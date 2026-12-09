package com.mobile.skwirl.feature.weather

import android.os.LocaleList
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.mobile.skwirl.core.designsystem.component.AtmosphereBackground
import com.mobile.skwirl.core.designsystem.component.WEATHER_SCENE_MILLIS
import com.mobile.skwirl.core.designsystem.component.WeatherScene
import com.mobile.skwirl.core.designsystem.component.WeatherSceneFrame
import com.mobile.skwirl.core.designsystem.component.WeatherSceneSpec
import com.mobile.skwirl.core.designsystem.theme.Atmosphere
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.dashboard.DashboardStateReducer
import com.mobile.skwirl.feature.weather.dashboard.Retrieved
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import com.mobile.skwirl.feature.weather.dashboard.Zagreb
import com.mobile.skwirl.feature.weather.dashboard.forecast
import com.mobile.skwirl.feature.weather.dashboard.snapshot
import com.mobile.skwirl.feature.weather.dashboard.ui.DashboardSamples
import com.mobile.skwirl.feature.weather.dashboard.ui.HomeMenu
import com.mobile.skwirl.feature.weather.dashboard.ui.WeatherDashboard
import com.mobile.skwirl.feature.weather.dashboard.ui.widthClass
import com.mobile.skwirl.feature.weather.location.CurrentLocationControls
import com.mobile.skwirl.feature.weather.location.CurrentLocationState
import com.mobile.skwirl.feature.weather.places.SavedPlacesActions
import com.mobile.skwirl.feature.weather.places.SavedPlacesUi
import com.mobile.skwirl.feature.weather.places.savedRows
import com.mobile.skwirl.feature.weather.search.ui.PlaceSearch
import com.mobile.skwirl.feature.weather.search.ui.PlaceSearchActions
import com.mobile.skwirl.feature.weather.search.ui.SearchSamples
import com.mobile.skwirl.feature.weather.settings.DiagnosticsSetting
import com.mobile.skwirl.feature.weather.settings.Settings
import com.mobile.skwirl.feature.weather.settings.SettingsActions
import com.mobile.skwirl.feature.weather.settings.SettingsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Clock
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone

private val SettingsSample =
    SettingsUiState(DiagnosticsSetting.Choice(false), hasRecentSearches = true, hasForecasts = false)

private const val SCENE_MIDPOINT = WEATHER_SCENE_MILLIS / 2_000f

private val NoSettingsActions = SettingsActions({}, {}, {}, {}, {}, {}, {})

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-rUS-w1040dp-h900dp-mdpi")
class WeatherScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    // The Roborazzi plugin sets the property only on record/verify/compare runs. On a plain unit-test run
    // captureRoboImage does nothing, so these tests still compose every state and are never skipped.
    private val directory = File(System.getProperty("roborazzi.output.dir") ?: "src/test/screenshots").absoluteFile
    private val systemLanguage = LocaleList.getEmptyLocaleList()
    private val originalZone = TimeZone.getDefault()
    private val originalLocale = Locale.getDefault()

    @Before
    fun pinEnvironment() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
    }

    @After
    fun restoreEnvironment() {
        Locale.setDefault(originalLocale)
        TimeZone.setDefault(originalZone)
    }

    @Test
    fun dashboard() {
        val samples = DashboardSamples
        val states =
            mapOf(
                "dashboard-welcome" to samples.empty,
                "dashboard-content" to samples.content,
                "dashboard-loading" to samples.loading,
                "dashboard-error" to samples.error,
                "dashboard-offline" to samples.offline,
                "dashboard-expired" to samples.expiredCoverage,
            )
        capture(states.keys, setOf("dashboard-content", "dashboard-welcome")) { name, width ->
            WeatherDashboard(states.getValue(name), {}, {}, {}, width = widthClass(width, 600.dp, 840.dp), menu = HomeMenu({}))
        }
    }

    /**
     * Every weather scene frozen at its midpoint over the atmosphere it plays on, light and dark. The app plays a scene
     * once for under 5 s (and never under reduced motion, which the other fixtures use), so this is where it is seen.
     */
    @Test
    @Config(qualifiers = "en-rUS-w800dp-h560dp-mdpi")
    fun weatherScenes() {
        val tiles =
            listOf(
                Triple(WeatherScene.SUN, Atmosphere.CLEAR, Daypart.DAY),
                Triple(WeatherScene.STARS, Atmosphere.CLEAR, Daypart.NIGHT),
                Triple(WeatherScene.CLOUDS, Atmosphere.CLOUDY, Daypart.DAY),
                Triple(WeatherScene.RAIN, Atmosphere.RAIN, Daypart.DAY),
                Triple(WeatherScene.STORM, Atmosphere.THUNDERSTORM, Daypart.NIGHT),
                Triple(WeatherScene.SNOW, Atmosphere.SNOW, Daypart.DAY),
                Triple(WeatherScene.WIND, Atmosphere.PARTLY_CLOUDY, Daypart.DAY),
            )
        var dark by mutableStateOf(false)
        rule.setContent {
            SkwirlTheme(darkTheme = dark, reduceMotion = true) {
                FlowRow(Modifier.size(800.dp, 520.dp).testTag("frame")) {
                    tiles.forEach { (scene, atmosphere, daypart) ->
                        AtmosphereBackground(atmosphere, daypart, Modifier.size(200.dp, 260.dp)) {
                            WeatherSceneFrame(WeatherSceneSpec(scene), timeSeconds = { SCENE_MIDPOINT }, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
        for (theme in listOf("light", "dark")) {
            dark = theme == "dark"
            rule.waitForIdle()
            rule.onNodeWithTag("frame").captureRoboImage(File(directory, "weather-scenes-$theme.png"))
        }
    }

    @Test
    fun settings() {
        val states =
            mapOf(
                "settings" to SettingsSample,
                // What the default, credential-free build shows.
                "settings-unavailable" to SettingsSample.copy(diagnostics = DiagnosticsSetting.Unavailable),
            )
        capture(states.keys, setOf("settings")) { name, _ ->
            Settings(states.getValue(name), NoSettingsActions, versionName = "1.0", applicationLocales = systemLanguage)
        }
    }

    /** The whole page, tall enough that nothing is below the fold. */
    @Test
    @Config(qualifiers = "en-rUS-w393dp-h2000dp-mdpi")
    fun settingsWholePage() {
        var dark by mutableStateOf(false)
        rule.setContent {
            SkwirlTheme(darkTheme = dark, reduceMotion = true) {
                Settings(
                    SettingsSample,
                    NoSettingsActions,
                    versionName = "1.0",
                    applicationLocales = systemLanguage,
                    modifier = Modifier.testTag("frame"),
                )
            }
        }
        for (theme in listOf("light", "dark")) {
            dark = theme == "dark"
            rule.waitForIdle()
            rule.onNodeWithTag("frame").captureRoboImage(File(directory, "settings-whole-page-$theme.png"))
        }
    }

    @Test
    fun search() {
        val samples = SearchSamples
        val states =
            mapOf(
                "search-idle" to samples.idle,
                "search-results" to samples.results,
                "search-empty" to samples.empty,
                "search-offline" to samples.offline,
                "location-rationale" to samples.recent,
                "location-denied" to samples.recent,
            )
        capture(states.keys, setOf("search-results")) { name, width ->
            val state = states.getValue(name)
            val location =
                when (name) {
                    "location-rationale" -> CurrentLocationState.RATIONALE
                    "location-denied" -> CurrentLocationState.DENIED
                    else -> CurrentLocationState.IDLE
                }
            PlaceSearch(
                state = state,
                query = rememberTextFieldState(state.query),
                actions = PlaceSearchActions({}, {}, {}, {}),
                width = widthClass(width, 600.dp, 840.dp),
                focusField = false,
                location = CurrentLocationControls(location, {}, {}, {}, {}, {}),
            )
        }
    }

    @Test
    @Config(qualifiers = "hr-rHR-w1040dp-h900dp-mdpi")
    fun croatianScreens() {
        val locale = Locale.forLanguageTag("hr-HR")
        val dashboard = DashboardStateReducer().reduce(snapshot(forecast()), null, Retrieved, locale)
        val names = setOf("hr-dashboard-content", "hr-dashboard-welcome", "hr-search-results", "hr-settings")
        capture(names, names) { name, width ->
            val window = widthClass(width, 600.dp, 840.dp)
            when (name) {
                "hr-dashboard-content" -> {
                    WeatherDashboard(dashboard, {}, {}, {}, width = window, menu = HomeMenu({}))
                }

                "hr-dashboard-welcome" -> {
                    WeatherDashboard(WeatherUiState.NoPlace, {}, {}, {}, width = window, menu = HomeMenu({}))
                }

                "hr-search-results" -> {
                    val sample = SearchSamples.results
                    PlaceSearch(
                        state = sample,
                        query = rememberTextFieldState(sample.query),
                        actions = PlaceSearchActions({}, {}, {}, {}),
                        width = window,
                        focusField = false,
                    )
                }

                "hr-settings" -> {
                    Settings(SettingsSample, NoSettingsActions, versionName = "1.0", applicationLocales = LocaleList(locale))
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w393dp-h852dp-mdpi")
    fun savedPlacesSheet() = captureSavedPlacesSheet("saved-places-sheet")

    @Test
    @Config(qualifiers = "en-rUS-w393dp-h852dp-mdpi", fontScale = 2f)
    fun savedPlacesSheetLargeText() = captureSavedPlacesSheet("saved-places-sheet-font200")

    private fun captureSavedPlacesSheet(name: String) {
        val clock = Clock.fixed(Retrieved, ZoneOffset.UTC)
        val rows = savedRows(listOf(Zagreb, SearchSamples.split), Zagreb, listOf(forecast(Zagreb), null), clock.instant(), Locale.US)
        var dark by mutableStateOf(false)
        rule.setContent {
            SkwirlTheme(darkTheme = dark, reduceMotion = true) {
                // The sheet's scrim is translucent: without this it composites over the test window's white.
                Box(Modifier.fillMaxSize().background(SkwirlTheme.colorScheme.background))
                PlacesSheet(
                    remember { MutableStateFlow(SavedPlacesUi.Content(rows)) },
                    false,
                    rememberPlacesHostState {},
                    SavedPlacesActions({}, {}, { _, _ -> true }, {}, {}, {}),
                )
            }
        }
        for (theme in listOf("light", "dark")) {
            dark = theme == "dark"
            rule.waitForIdle()
            rule.onNode(isDialog()).captureRoboImage(File(directory, "$name-$theme.png"))
        }
    }

    private data class Frame(
        val name: String,
        val size: String,
        val width: Dp,
        val scale: Float,
        val dark: Boolean,
    ) {
        val filename get() = "$name-$size-${if (dark) "dark" else "light"}.png"
    }

    private fun capture(
        names: Set<String>,
        largeText: Set<String>,
        content: @Composable (String, Dp) -> Unit,
    ) {
        val frames =
            buildList {
                for (name in names) {
                    for (dark in listOf(false, true)) {
                        add(Frame(name, "compact", 393.dp, 1f, dark))
                        add(Frame(name, "expanded", 1040.dp, 1f, dark))
                        if (name in largeText) add(Frame(name, "font200", 393.dp, 2f, dark))
                    }
                }
            }
        var frame by mutableStateOf(frames.first())
        rule.setContent {
            key(frame) {
                CompositionLocalProvider(LocalDensity provides Density(1f, frame.scale)) {
                    SkwirlTheme(darkTheme = frame.dark, reduceMotion = true) {
                        Box(Modifier.size(frame.width, 852.dp).testTag("frame")) {
                            content(frame.name, frame.width)
                        }
                    }
                }
            }
        }
        for (next in frames) {
            frame = next
            rule.waitForIdle()
            rule.onNodeWithTag("frame").captureRoboImage(File(directory, next.filename))
        }
    }
}
