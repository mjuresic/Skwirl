package com.mobile.skwirl.benchmark

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.mobile.skwirl.BuildConfig
import com.mobile.skwirl.core.data.local.ForecastCache
import com.mobile.skwirl.core.data.search.OpenMeteoPlaceSearchRepository
import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoForecastClient
import com.mobile.skwirl.core.domain.network.NetworkMonitor
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.result.DomainResult
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import java.time.Clock
import java.time.Duration
import java.time.ZoneId

/** Loads recorded fixtures before the harness launches the weather UI. */
internal object BenchmarkHooks {
    fun startFixtureSetup(activity: ComponentActivity): Boolean {
        if (!activity.intent.getBooleanExtra(SEED_FIXTURES_EXTRA, false)) return false

        val status =
            Button(activity).apply {
                setAllCaps(false)
                text = "Preparing benchmark fixtures…"
                isEnabled = false
                setOnClickListener { activity.finish() }
            }
        val layout =
            FrameLayout(activity).apply {
                addView(status, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
            }
        activity.setContentView(layout)
        activity.lifecycleScope.launch {
            status.text = prepareFixtures(activity.applicationContext)
            // Hold the final status until the harness acknowledges it.
            status.isEnabled = true
        }
        return true
    }
}

private suspend fun prepareFixtures(context: Context): String {
    if (BuildConfig.FIREBASE_CONFIGURED) {
        return "${FAILURE_PREFIX}Use -Pskwirl.disableFirebase=true for performance runs"
    }

    return withContext(Dispatchers.IO) {
        runCatching {
            withTimeoutOrNull(SEED_TIMEOUT_MS) {
                val graph = EntryPointAccessors.fromApplication(context, BenchmarkFixtureGraph::class.java)
                if (graph.networkMonitor().isOnline.first()) {
                    "${FAILURE_PREFIX}Disconnect Wi-Fi and mobile data before running performance tests"
                } else {
                    seedFixtures(context, graph)
                    "Benchmark fixtures ready"
                }
            } ?: "${FAILURE_PREFIX}Fixture setup timed out"
        }.getOrElse { failure ->
            if (failure is CancellationException) throw failure
            // Exception messages can contain device or request details.
            "${FAILURE_PREFIX}${failure.javaClass.simpleName}"
        }
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BenchmarkFixtureGraph {
    fun forecastCache(): ForecastCache

    fun placeLibrary(): PlaceLibrary

    fun networkMonitor(): NetworkMonitor
}

private suspend fun seedFixtures(
    context: Context,
    graph: BenchmarkFixtureGraph,
) {
    val clock = Clock.systemUTC()
    val search = OpenMeteoPlaceSearchRepository.create(clock, Dispatchers.IO, fixtureClient(context.fixture("geocoding_split.json")))
    val split = search.search("Split").fixtureValue().first { it.name == "Split" && it.timeZone == ZAGREB.timeZone }
    val forecasts = JSONArray(context.fixture("forecast_zagreb_split.json"))
    listOf(ZAGREB, split).forEachIndexed { index, place ->
        // Each place is fetched alone, so drop the multi-location fixture's location_id (index 0 or null expected).
        val body =
            forecasts
                .getJSONObject(index)
                .apply { remove("location_id") }
                .toString()
                .shiftedTo(clock)
        val client = OpenMeteoForecastClient.create(clock, Dispatchers.IO, fixtureClient(body))
        graph.forecastCache().replace(place, client.fetchForecast(place).fixtureValue().forecast)
    }
    graph.placeLibrary().apply {
        clearRecent()
        setSaved(split, true)
        setSaved(ZAGREB, true)
        choose(split)
        choose(ZAGREB)
    }
}

private fun Context.fixture(name: String): String = assets.open(name).bufferedReader().use { it.readText() }

private fun fixtureClient(body: String): OkHttpClient =
    OkHttpClient
        .Builder()
        .addInterceptor { chain ->
            Response
                .Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(HTTP_OK)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }.build()

private fun String.shiftedTo(clock: Clock): String {
    val recordedAt = requireNotNull(CURRENT_TIME.find(this)).groupValues[1].toLong()
    val secondsPerDay = Duration.ofDays(1).seconds
    val shift = Math.floorDiv(clock.instant().epochSecond - recordedAt, secondsPerDay) * secondsPerDay
    return UNIX_TIME.replace(this) { (it.value.toLong() + shift).toString() }
}

private fun <T> DomainResult<T, *>.fixtureValue(): T =
    when (this) {
        is DomainResult.Success -> value
        is DomainResult.Failure -> error("Could not decode benchmark fixture: $error")
    }

private const val SEED_FIXTURES_EXTRA = "skwirl.benchmark.seedFixtures"
private const val FAILURE_PREFIX = "Benchmark fixtures failed. "
private const val SEED_TIMEOUT_MS = 15_000L
private const val HTTP_OK = 200
private val CURRENT_TIME = Regex(""""current":\{"time":(\d+)""")
private val UNIX_TIME = Regex("""(?<![\d.])1\d{9}(?![\d.])""")
private val ZAGREB =
    Place(
        name = "Zagreb",
        timeZone = ZoneId.of("Europe/Zagreb"),
        coordinates = Coordinates.of(latitude = 45.815, longitude = 15.982),
        country = "Croatia",
    )
