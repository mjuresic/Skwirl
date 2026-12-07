package com.mobile.skwirl.core.domain.weather

import com.mobile.skwirl.core.domain.time.toLocalDateIn
import java.time.LocalDate

/**
 * Returns all [Forecast.hourly] entries falling on the given location-local [date] in
 * [com.mobile.skwirl.core.domain.place.Place.timeZone].
 */
fun Forecast.hourlyForLocalDate(date: LocalDate): List<HourlyForecast> = hourly.filter { it.time.toLocalDateIn(place.timeZone) == date }
