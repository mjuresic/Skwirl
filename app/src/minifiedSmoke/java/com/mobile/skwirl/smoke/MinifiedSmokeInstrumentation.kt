package com.mobile.skwirl.smoke

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import android.security.NetworkSecurityPolicy
import androidx.lifecycle.ViewModelProvider
import com.mobile.skwirl.MainActivity
import com.mobile.skwirl.core.data.search.OpenMeteoPlaceSearchRepository
import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoForecastClient
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.feature.weather.dashboard.WeatherDashboardViewModel
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.time.Clock
import java.time.ZoneId

/**
 * Checks that the R8-minified app still works along the weather data path. Run it with
 * `am instrument -w com.mobile.skwirl.smoke/com.mobile.skwirl.smoke.MinifiedSmokeInstrumentation`.
 *
 * A pass ends with `smoke=PASS` and `INSTRUMENTATION_CODE: -1`. A failed check throws, which crashes the process and is
 * reported as `Process crashed` with the stack trace in logcat.
 *
 * Offline by default: HTTP is answered from recorded responses. `-e live true` adds one real request to Open-Meteo for
 * the public Zagreb city centre.
 */
class MinifiedSmokeInstrumentation : Instrumentation() {
    private var live = false

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        live = arguments?.getString("live").toBoolean()
        start()
    }

    override fun onStart() {
        // Application.onCreate has run once the main thread is idle.
        waitForIdleSync()
        val report = Bundle()
        runBlocking {
            withTimeout(TIMEOUT_MILLIS) { runChecks(report) }
        }
        report.putString("smoke", "PASS")
        finish(Activity.RESULT_OK, report)
    }

    private suspend fun runChecks(report: Bundle) {
        check(!NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted) { "cleartext traffic is permitted" }
        report.putString("cleartextPermitted", "false")

        val clock = Clock.systemUTC()
        val graph = EntryPointAccessors.fromApplication(targetContext.applicationContext, SmokeEntryPoint::class.java)

        // Retrofit, OkHttp and kotlinx.serialization: both endpoints decode their recorded responses.
        val places =
            OpenMeteoPlaceSearchRepository
                .create(clock, Dispatchers.IO, fixtureClient(targetContext.assets.readText("geocoding_split.json")))
                .search("Split")
                .orThrow()
        check(places.any { it.name == "Split" }) { "geocoding fixture did not decode" }
        report.putString("geocodingPlaces", places.size.toString())

        val body = targetContext.assets.readText("forecast_zagreb.json").shiftedTo(clock.instant())
        val remote =
            OpenMeteoForecastClient
                .create(clock, Dispatchers.IO, fixtureClient(body))
                .fetchForecast(zagreb)
                .orThrow()
        check(remote.warnings.isEmpty()) { "forecast fixture decoded partially: ${remote.warnings}" }

        // Room and the repository from the Hilt graph: a fresh cache entry is served without any request.
        graph.forecastCache().replace(zagreb, remote.forecast)
        val snapshot = graph.weatherRepository().observeForecast(zagreb).first()
        val cached = checkNotNull(snapshot.forecast) { "repository returned no cached forecast" }
        check(cached.hourly.isNotEmpty() && cached.daily.isNotEmpty() && snapshot.lastError == null) {
            "unexpected snapshot: ${cached.hourly.size} hours, ${cached.daily.size} days, ${snapshot.lastError}"
        }
        report.putString("cachedHours", cached.hourly.size.toString())
        report.putString("cachedDays", cached.daily.size.toString())

        graph.placeLibrary().choose(zagreb)
        report.putString(
            "dashboardHours",
            dashboardContent()
                .hourly.hours.size
                .toString(),
        )

        if (live) {
            graph.weatherRepository().refresh(zagreb).orThrow()
            report.putString("liveRefresh", "OK")
        }
    }

    /** The Hilt ViewModel, on the persisted fixture place, renders what was just cached. */
    private suspend fun dashboardContent(): WeatherUiState.Content {
        val intent = Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val activity = startActivitySync(intent) as MainActivity
        lateinit var viewModel: WeatherDashboardViewModel
        runOnMainSync { viewModel = ViewModelProvider(activity)[WeatherDashboardViewModel::class.java] }
        val state = viewModel.uiState.first { it !is WeatherUiState.Loading }
        runOnMainSync { activity.finish() }
        return checkNotNull(state as? WeatherUiState.Content) { "dashboard shows ${state.javaClass.simpleName}" }
    }

    private fun <T> DomainResult<T, *>.orThrow(): T =
        when (this) {
            is DomainResult.Success -> value
            is DomainResult.Failure -> error("smoke step failed: $error")
        }

    private companion object {
        const val TIMEOUT_MILLIS = 60_000L

        /** Same public city-centre point as the recorded fixture and the dashboard's demo place. */
        val zagreb =
            Place(
                name = "Zagreb",
                timeZone = ZoneId.of("Europe/Zagreb"),
                coordinates = Coordinates.of(latitude = 45.815, longitude = 15.982),
                country = "Croatia",
            )
    }
}
