package com.mobile.skwirl.core.data.journey

import kotlinx.serialization.SerialName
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
    val steps: List<DirectionsStep> = emptyList(),
    /** Mapbox `driving-traffic` only, and only when there are any (V-012). OSRM never sends it. */
    val incidents: List<DirectionsIncident> = emptyList(),
)

/** A live traffic report on a leg. Geometry indices count the leg's own vertices, from 0 at its start. */
@Serializable
internal class DirectionsIncident(
    val type: String? = null,
    val description: String? = null,
    val closed: Boolean = false,
    @SerialName("geometry_index_start") val geometryIndexStart: Int? = null,
    @SerialName("geometry_index_end") val geometryIndexEnd: Int? = null,
)

/** One manoeuvre's stretch of road. Only the road's name and sign number are read: never instructions (V-011). */
@Serializable
internal class DirectionsStep(
    val distance: Double,
    val name: String? = null,
    val ref: String? = null,
)

@Serializable
internal class DirectionsAnnotation(
    val distance: List<Double>? = null,
    val duration: List<Double>? = null,
)
