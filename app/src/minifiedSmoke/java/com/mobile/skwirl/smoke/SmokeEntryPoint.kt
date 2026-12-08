package com.mobile.skwirl.smoke

import com.mobile.skwirl.core.data.cache.ForecastCache
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.weather.WeatherRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** What the smoke run takes from the app's real Hilt graph. Part of the `minifiedSmoke` build type only. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SmokeEntryPoint {
    fun weatherRepository(): WeatherRepository

    fun forecastCache(): ForecastCache

    fun placeLibrary(): PlaceLibrary
}
