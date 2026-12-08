package com.mobile.skwirl.core.data.weather.repository

import com.mobile.skwirl.core.data.weather.ForecastRemoteDataSource
import com.mobile.skwirl.core.data.weather.RemoteForecast
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.CopyOnWriteArrayList

private typealias RemoteResult = DomainResult<RemoteForecast, WeatherError>

/** Records every request; tests set [respond], or [hold] to keep requests in flight until they release them. */
internal class FakeForecastRemoteDataSource : ForecastRemoteDataSource {
    val requests = CopyOnWriteArrayList<Place>()

    var respond: suspend (Place) -> RemoteResult = { error("Unexpected request") }

    fun hold(): CompletableDeferred<RemoteResult> {
        val gate = CompletableDeferred<RemoteResult>()
        respond = { gate.await() }
        return gate
    }

    fun fail(error: WeatherError) {
        respond = { DomainResult.Failure(error) }
    }

    override suspend fun fetchForecast(place: Place): RemoteResult {
        requests += place
        return respond(place)
    }
}
