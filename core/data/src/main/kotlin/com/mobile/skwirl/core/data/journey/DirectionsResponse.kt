package com.mobile.skwirl.core.data.journey

import kotlinx.serialization.Serializable

@Serializable
internal class DirectionsResponse(
    val code: String,
    val routes: List<DirectionsRoute> = emptyList(),
    val waypoints: List<DirectionsWaypoint> = emptyList(),
)

@Serializable
internal class DirectionsRoute(
    val geometry: DirectionsGeometry,
    val legs: List<DirectionsLeg>,
)

@Serializable
internal class DirectionsGeometry(
    val type: String,
    val coordinates: List<List<Double>>,
)

@Serializable
internal class DirectionsWaypoint(
    val location: List<Double>,
)

@Serializable
internal class DirectionsLeg(
    val distance: Double? = null,
    val duration: Double? = null,
    val annotation: DirectionsAnnotation? = null,
)

@Serializable
internal class DirectionsAnnotation(
    val distance: List<Double>? = null,
    val duration: List<Double>? = null,
)
