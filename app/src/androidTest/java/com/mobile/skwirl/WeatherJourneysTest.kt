// The per-test database reuses :core:data's internal production Room wiring.
@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package com.mobile.skwirl

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.mobile.skwirl.core.data.cache.CacheRetentionPolicy
import com.mobile.skwirl.core.data.cache.ForecastCache
import com.mobile.skwirl.core.data.cache.SkwirlWeatherDatabase
import com.mobile.skwirl.core.data.cache.WeatherCacheModule
import com.mobile.skwirl.core.data.di.ConnectivityModule
import com.mobile.skwirl.core.data.di.IoDispatcher
import com.mobile.skwirl.core.data.di.NetworkModule
import com.mobile.skwirl.core.data.di.OpenMeteoHttp
import com.mobile.skwirl.core.data.di.TimeModule
import com.mobile.skwirl.core.data.location.LocationModule
import com.mobile.skwirl.core.domain.journey.SavedJourneyLibrary
import com.mobile.skwirl.core.domain.location.LocationProvider
import com.mobile.skwirl.core.domain.location.LocationResult
import com.mobile.skwirl.core.domain.location.ReverseGeocoder
import com.mobile.skwirl.core.domain.location.TimeZoneLookup
import com.mobile.skwirl.core.domain.network.NetworkMonitor
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.SavedForecastReader
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Duration
import java.util.concurrent.atomic.AtomicInteger
import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton
import com.mobile.skwirl.feature.weather.R as WeatherR

private const val TIMEOUT_MS = 10_000L
private const val CACHED_AGE_MINUTES = 20

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@UninstallModules(
    WeatherCacheModule::class,
    ConnectivityModule::class,
    NetworkModule::class,
    TimeModule::class,
    LocationModule::class,
)
class WeatherJourneysTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject
    internal lateinit var database: SkwirlWeatherDatabase

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val fixtures = WeatherJourneyFixtures()
    private val locationRequests = AtomicInteger()

    @BindValue
    @JvmField
    @OpenMeteoHttp
    val http: OkHttpClient = fixtures.http

    @BindValue
    @JvmField
    val clock: Clock = fixtures.clock

    @BindValue
    @JvmField
    val network: NetworkMonitor = fixtures.monitor

    @BindValue
    @JvmField
    val location: LocationProvider =
        LocationProvider {
            locationRequests.incrementAndGet()
            LocationResult.Unavailable
        }

    @BindValue
    @JvmField
    val reverseGeocoder: ReverseGeocoder = ReverseGeocoder { null }

    @BindValue
    @JvmField
    val timeZoneLookup: TimeZoneLookup = TimeZoneLookup { FIXTURE_ZONE }

    @Before
    fun inject() {
        hilt.inject()
    }

    @After
    fun closeDatabase() {
        if (::database.isInitialized) database.close()
    }

    @Test
    fun searchCityAndReadForecast() {
        ActivityScenario.launch(MainActivity::class.java).use {
            searchAndSelectCity()
            show(currentTemperature(INITIAL_TEMPERATURE))
            show(hasText(string(WeatherR.string.weather_hourly_title)))
            show(hasContentDescription(degrees(HOURLY_TEMPERATURE), substring = true))
            // The daily heading counts the days shown (W-023); the fixture has one day.
            show(hasText(quantity(WeatherR.plurals.weather_daily_title, 1)))
            show(hasContentDescription(quantity(WeatherR.plurals.weather_spoken_high, DAILY_HIGH), substring = true))
            show(currentTemperature(INITIAL_TEMPERATURE))
        }
    }

    @Test
    fun restoreCachedForecastOffline() {
        ActivityScenario.launch(MainActivity::class.java).use {
            searchAndSelectCity()
            show(currentTemperature(INITIAL_TEMPERATURE))
        }

        val responsesBeforeRelaunch = fixtures.successfulForecastResponses
        assertTrue("The initial launch must fetch the fixture", responsesBeforeRelaunch > 0)
        fixtures.clock.advanceBy(Duration.ofMinutes(CACHED_AGE_MINUTES.toLong()))
        fixtures.online.value = false
        ActivityScenario.launch(MainActivity::class.java).use {
            await(describes(string(WeatherR.string.weather_change_place, FIXTURE_CITY))).assertIsDisplayed()
            show(currentTemperature(INITIAL_TEMPERATURE))
            val offline = hasText(string(WeatherR.string.weather_banner_offline_title))
            show(offline)
            show(hasText(quantity(WeatherR.plurals.weather_age_minutes, CACHED_AGE_MINUTES), substring = true))
            assertEquals("Offline restore must not receive a fresh response", responsesBeforeRelaunch, fixtures.successfulForecastResponses)

            // Reconnection refreshes stale data through the production dashboard's reconnect handling.
            fixtures.forecastTemperature = REFRESHED_TEMPERATURE
            fixtures.online.value = true
            show(currentTemperature(REFRESHED_TEMPERATURE))
            compose.onNode(offline).assertDoesNotExist()
            assertTrue("Recovery must fetch a new fixture", fixtures.successfulForecastResponses > responsesBeforeRelaunch)
        }
    }

    @Test
    fun locationPermissionDenied() {
        val device = UiDevice.getInstance(instrumentation)
        resetLocationPermissions()
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                val useLocation = action(WeatherR.string.location_use)
                show(useLocation).performClick()
                denyLocation(device)
                show(describes(string(WeatherR.string.location_denied)))

                show(useLocation).performClick()
                show(describes(string(WeatherR.string.location_rationale)))
                show(describes(string(WeatherR.string.location_continue_description))).performClick()
                denyLocation(device)

                val openSettings = describes(string(WeatherR.string.location_open_settings_description))
                show(describes(string(WeatherR.string.location_blocked)))
                visitAppSettings(device, openSettings)
                show(openSettings)
                assertTrue(
                    "Returning from Settings must not reopen the permission dialog",
                    device.wait(Until.gone(denyButton), TIMEOUT_MS),
                )
                searchAndSelectCity()
                show(currentTemperature(INITIAL_TEMPERATURE))
                assertEquals("The location provider should never run after denials", 0, locationRequests.get())
            }
        } finally {
            resetLocationPermissions()
        }
    }

    private fun searchAndSelectCity() {
        show(action(WeatherR.string.weather_search_for_place)).performClick()
        val field = SemanticsMatcher.expectValue(SemanticsProperties.HintText, string(WeatherR.string.search_field_label))
        await(field).performTextReplacement(FIXTURE_CITY)
        val result = string(WeatherR.string.search_result_spoken_name_region_country, FIXTURE_CITY, FIXTURE_REGION, FIXTURE_COUNTRY)
        await(describes(result)).performClick()
        await(describes(string(WeatherR.string.weather_change_place, FIXTURE_CITY))).assertIsDisplayed()
    }

    private fun denyLocation(device: UiDevice) {
        val deny = device.wait(Until.findObject(denyButton), TIMEOUT_MS)
        assertNotNull("Expected the system location permission dialog", deny)
        checkNotNull(deny).click()
        assertTrue("The system permission dialog should close after denial", device.wait(Until.gone(denyButton), TIMEOUT_MS))
    }

    private fun visitAppSettings(
        device: UiDevice,
        openSettings: SemanticsMatcher,
    ) {
        show(openSettings).performClick()
        val settingsPackage = "com.android.settings"
        val appLabel = context.applicationInfo.loadLabel(context.packageManager).toString()
        try {
            assertTrue(
                "Expected Skwirl's app details in system Settings",
                device.wait(Until.hasObject(By.pkg(settingsPackage).text(appLabel)), TIMEOUT_MS),
            )
        } finally {
            if (device.currentPackageName == settingsPackage) device.pressBack()
        }
    }

    private fun resetLocationPermissions() {
        val automation = instrumentation.uiAutomation
        for (permission in listOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)) {
            if (context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
                automation.revokeRuntimePermission(context.packageName, permission)
            }
            val command = "pm clear-permission-flags ${context.packageName} $permission user-set user-fixed"
            val output =
                ParcelFileDescriptor
                    .AutoCloseInputStream(automation.executeShellCommand(command))
                    .bufferedReader()
                    .use { it.readText() }
            assertTrue("Unable to clear location permission flags: $output", output.isBlank())
        }
    }

    private fun show(matcher: SemanticsMatcher) = await(matcher).performScrollTo().assertIsDisplayed()

    private fun await(matcher: SemanticsMatcher) =
        compose.onNode(matcher).also {
            compose.waitUntil("one node matching ${matcher.description}", TIMEOUT_MS) {
                compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1
            }
        }

    private fun action(id: Int) = hasText(string(id)) and hasClickAction()

    private fun currentTemperature(amount: Int) = hasContentDescription(degrees(amount), substring = true)

    private fun describes(label: String) = hasContentDescription(label)

    private fun degrees(amount: Int) = quantity(WeatherR.plurals.weather_spoken_degrees_celsius, amount)

    private fun quantity(
        id: Int,
        amount: Int,
    ) = context.resources.getQuantityString(id, amount, amount)

    private fun string(
        id: Int,
        vararg args: Any,
    ) = context.getString(id, *args)

    private val denyButton =
        By.res(
            Pattern.compile(
                """com\.(android|google\.android)\.permissioncontroller:id/permission_deny_(?:(?:and_)?dont_ask_again_)?button""",
            ),
        )

    @Module
    @InstallIn(SingletonComponent::class)
    object CacheModule {
        @Provides
        @Singleton
        internal fun database(
            @ApplicationContext context: Context,
        ): SkwirlWeatherDatabase = Room.inMemoryDatabaseBuilder(context, SkwirlWeatherDatabase::class.java).build()

        @Provides
        @Singleton
        internal fun library(
            database: SkwirlWeatherDatabase,
            @IoDispatcher io: CoroutineDispatcher,
        ): PlaceLibrary = WeatherCacheModule.providePlaceLibrary(database, io)

        @Provides
        @Singleton
        internal fun savedJourneys(
            database: SkwirlWeatherDatabase,
            @IoDispatcher io: CoroutineDispatcher,
        ): SavedJourneyLibrary = WeatherCacheModule.provideSavedJourneyLibrary(database, io)

        @Provides
        @Singleton
        internal fun savedForecasts(
            database: SkwirlWeatherDatabase,
            clock: Clock,
            @IoDispatcher io: CoroutineDispatcher,
        ): SavedForecastReader = WeatherCacheModule.provideSavedForecastReader(database, clock, io)

        @Provides
        @Singleton
        internal fun cache(
            database: SkwirlWeatherDatabase,
            clock: Clock,
            @IoDispatcher io: CoroutineDispatcher,
        ): ForecastCache = WeatherCacheModule.provideForecastCache(database, clock, io, CacheRetentionPolicy.Default)
    }
}
