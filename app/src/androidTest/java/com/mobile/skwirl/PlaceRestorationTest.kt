package com.mobile.skwirl

import androidx.activity.compose.setContent
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mobile.skwirl.core.data.cache.ForecastCache
import com.mobile.skwirl.core.data.di.SearchModule
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.WeatherSource
import com.mobile.skwirl.feature.weather.WeatherPlacesHost
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

@OptIn(ExperimentalTestApi::class)
@UninstallModules(SearchModule::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class PlaceRestorationTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject
    lateinit var library: PlaceLibrary

    @Inject
    lateinit var cache: ForecastCache

    @Inject
    lateinit var clock: Clock

    private suspend fun seedForecast(place: Place) {
        val now = clock.instant()
        val hour = now.truncatedTo(ChronoUnit.HOURS)
        val temperature =
            com.mobile.skwirl.core.domain.weather
                .Celsius(18.0)
        cache.replace(
            place,
            Forecast(
                place = place,
                source = WeatherSource.OpenMeteo,
                retrievedAt = now,
                currentExpiresAt = now.plusSeconds(900),
                forecastExpiresAt = now.plusSeconds(3600),
                hourly =
                    listOf(
                        HourlyForecast(
                            hour,
                            temperature,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                        ),
                    ),
            ),
        )
    }

    private val town = Place("Krk", ZoneId.of("Europe/Zagreb"), Coordinates.of(45.027, 14.575), "Town", "Croatia")
    private val island = town.copy(region = "Island", coordinates = Coordinates.of(45.08, 14.61))

    @BindValue
    @JvmField
    val geocoder: PlaceSearchRepository =
        object : PlaceSearchRepository {
            override suspend fun search(
                query: String,
                limit: Int,
                language: String?,
                near: Coordinates?,
            ) = DomainResult.Success(listOf(town, island))
        }

    @Test
    fun expandedSearchKeepsPreviousDetailUntilDisambiguatedPick() {
        hilt.inject()
        val previous = Place("Zagreb", ZoneId.of("Europe/Zagreb"), Coordinates.of(45.815, 15.982))
        runBlocking {
            seedForecast(previous)
            seedForecast(island)
            library.choose(previous)
        }
        ActivityScenario.launch(MainActivity::class.java).use { host ->
            host.onActivity { activity ->
                activity.setContent {
                    DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(1000.dp, 640.dp))) {
                        SkwirlTheme { WeatherPlacesHost(onSearch = {}, searchTransition = null) }
                    }
                }
            }
            compose.waitUntil(10_000) { compose.onAllNodes(hasText("Zagreb")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hasContentDescription("Search for a place")).performClick()
            compose.onNodeWithTag("searchField").performTextReplacement("Krk")
            val result = hasContentDescription("Krk, Island, Croatia")
            compose.waitUntil(10_000) { compose.onAllNodes(result).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Zagreb").assertExists()
            compose.onNode(result).performClick()
            compose.waitUntil(10_000) { compose.onAllNodes(hasText("Krk")).fetchSemanticsNodes().isNotEmpty() }
            org.junit.Assert.assertEquals(island, runBlocking { library.selected.first() })
        }
    }

    @Test
    fun chooseBeforeDashboardCollectsThenRecreateAndSaveAcrossRelaunch() {
        hilt.inject()
        val place = Place("Split", ZoneId.of("Europe/Zagreb"), Coordinates.of(43.508, 16.440))
        val selector = hasContentDescription("Split, change place")
        ActivityScenario.launch(MainActivity::class.java).use { host ->
            host.moveToState(Lifecycle.State.CREATED)
            runBlocking {
                seedForecast(place)
                library.setSaved(place, false)
                library.choose(place)
            }
            host.recreate()
            host.moveToState(Lifecycle.State.RESUMED)
            compose.waitUntil(10_000) { compose.onAllNodes(selector).fetchSemanticsNodes().size == 1 }
            compose.onAllNodes(selector).assertCountEquals(1)
            compose.onNode(hasContentDescription("Save Split")).performClick()
            compose.waitUntil(
                10_000,
            ) { compose.onAllNodes(hasContentDescription("Remove Split from saved")).fetchSemanticsNodes().isNotEmpty() }
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10_000) { compose.onAllNodes(selector).fetchSemanticsNodes().size == 1 }
            compose.waitUntil(
                10_000,
            ) { compose.onAllNodes(hasContentDescription("Remove Split from saved")).fetchSemanticsNodes().isNotEmpty() }
            assertTrue(runBlocking { library.saved.first().contains(place) })
        }
    }
}
