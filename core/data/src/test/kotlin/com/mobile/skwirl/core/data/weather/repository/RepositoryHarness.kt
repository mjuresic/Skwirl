package com.mobile.skwirl.core.data.weather.repository

import app.cash.turbine.ReceiveTurbine
import com.mobile.skwirl.core.data.local.ForecastCache
import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures
import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures.baseInstant
import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures.zagreb
import com.mobile.skwirl.core.data.local.RoomForecastCache
import com.mobile.skwirl.core.data.local.SkwirlWeatherDatabase
import com.mobile.skwirl.core.data.weather.MappingWarning
import com.mobile.skwirl.core.data.weather.RemoteForecast
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.testing.time.MutableClock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Real in-memory Room cache and a fake remote on virtual time. */
internal class RepositoryHarness(
    val scope: TestScope,
    database: SkwirlWeatherDatabase,
    decorate: (ForecastCache) -> ForecastCache,
) {
    val clock = MutableClock(initialInstant = baseInstant)
    val remote = FakeForecastRemoteDataSource()
    val cache = RoomForecastCache(database, clock, StandardTestDispatcher(scope.testScheduler))
    val repository = OfflineFirstWeatherRepository(remote, decorate(cache), clock, scope.backgroundScope)

    /** A forecast retrieved "now" by the test clock. */
    fun forecast(
        place: Place = zagreb,
        hours: Int = 6,
        baseTemp: Double = 18.5,
    ): Forecast = ForecastCacheTestFixtures.sampleForecast(place, clock.instant(), hours = hours, baseTemp = baseTemp)

    fun success(
        forecast: Forecast,
        vararg warnings: MappingWarning,
    ) = DomainResult.Success(RemoteForecast(forecast, warnings.toList()))

    fun succeed() {
        remote.respond = { place -> success(forecast(place)) }
    }
}

internal fun repositoryTest(
    decorate: (ForecastCache) -> ForecastCache = { it },
    body: suspend RepositoryHarness.() -> Unit,
) = runTest {
    val database = ForecastCacheTestFixtures.createInMemoryDatabase()
    try {
        RepositoryHarness(this, database, decorate).body()
    } finally {
        database.close()
    }
}

/** Skips the in-progress snapshots and returns the first one reporting that the refresh ended. */
internal suspend fun ReceiveTurbine<ForecastSnapshot>.awaitSettled(): ForecastSnapshot {
    var snapshot = awaitItem()
    while (snapshot.isRefreshing) {
        snapshot = awaitItem()
    }
    return snapshot
}
