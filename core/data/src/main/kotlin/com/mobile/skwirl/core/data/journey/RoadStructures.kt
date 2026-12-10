package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.domain.journey.RoadStructure
import com.mobile.skwirl.core.domain.journey.RoadStructureKind
import com.mobile.skwirl.core.domain.journey.Route
import com.mobile.skwirl.core.domain.journey.RoutePosition
import kotlin.math.roundToLong

private const val POLYLINE6_SCALE = 1e6
private const val POLYLINE_CHUNK_BITS = 5
private const val POLYLINE_CHUNK_MASK = 0x1f
private const val POLYLINE_CONTINUE = 0x20
private const val POLYLINE_OFFSET = 63
private const val METERS_PER_KILOMETER = 1_000.0

/** Edges of one kind this close together are one structure: a bridge mapped as several ways is still one bridge. */
private const val MERGE_GAP_METERS = 50.0

/** Shorter bridges rarely close for wind; shorter tunnels are not worth a line on a trip summary. */
internal const val MIN_BRIDGE_METERS = 500.0
internal const val MIN_TUNNEL_METERS = 500.0

/** A road number such as "A6", "E 65" or "D102": names a road, never a bridge or a tunnel. */
private val ROAD_REF = Regex("""^[A-Z]{1,3} ?\d+[A-Za-z]?$""")

/** One map-matched road edge: its length in kilometres as Valhalla reports it. */
internal class StructureEdge(
    val lengthKilometers: Double,
    val bridge: Boolean,
    val tunnel: Boolean,
    val names: List<String>,
)

/** A slice of the route's vertices, short enough for one trace request. */
internal class RouteChunk(
    val vertices: List<RoutePosition>,
) {
    val startMeters: Double get() = vertices.first().distanceMeters
    val endMeters: Double get() = vertices.last().distanceMeters
}

/**
 * Splits [route] into consecutive slices of at most [maxMeters] that share their end vertices. A single segment
 * longer than the limit still gets its own slice: the service then rejects it and the lookup fails honestly.
 */
internal fun routeChunks(
    route: Route,
    maxMeters: Double,
): List<RouteChunk> {
    val vertices = route.vertices
    val chunks = mutableListOf<RouteChunk>()
    var start = 0
    while (start < vertices.lastIndex) {
        var end = start + 1
        while (end < vertices.lastIndex && vertices[end + 1].distanceMeters - vertices[start].distanceMeters <= maxMeters) end++
        chunks += RouteChunk(vertices.subList(start, end + 1))
        start = end
    }
    return chunks
}

/** Google's encoded polyline at six decimals, latitude first, as Valhalla's `encoded_polyline` expects. */
internal fun encodePolyline6(vertices: List<RoutePosition>): String {
    val out = StringBuilder()
    var latitude = 0L
    var longitude = 0L
    for (vertex in vertices) {
        val nextLatitude = (vertex.point.latitude * POLYLINE6_SCALE).roundToLong()
        val nextLongitude = (vertex.point.longitude * POLYLINE6_SCALE).roundToLong()
        out.appendPolylineValue(nextLatitude - latitude)
        out.appendPolylineValue(nextLongitude - longitude)
        latitude = nextLatitude
        longitude = nextLongitude
    }
    return out.toString()
}

private fun StringBuilder.appendPolylineValue(delta: Long) {
    var value = if (delta < 0) (delta shl 1).inv() else delta shl 1
    while (value >= POLYLINE_CONTINUE) {
        append(((POLYLINE_CONTINUE or (value and POLYLINE_CHUNK_MASK.toLong()).toInt()) + POLYLINE_OFFSET).toChar())
        value = value shr POLYLINE_CHUNK_BITS
    }
    append((value.toInt() + POLYLINE_OFFSET).toChar())
}

/**
 * Places a chunk's bridge and tunnel edges on the route. Edge lengths are the matcher's own measure of the same road,
 * so they are scaled onto the chunk's route distance, as road spans are (V-011). Null when the lengths are unusable.
 */
internal fun chunkStructures(
    chunk: RouteChunk,
    edges: List<StructureEdge>,
): List<RoadStructure>? {
    val total = edges.sumOf { it.lengthKilometers }
    if (!total.isFinite() || total <= 0.0 || edges.any { it.lengthKilometers < 0.0 }) return null
    val scale = (chunk.endMeters - chunk.startMeters) / (total * METERS_PER_KILOMETER)
    var at = chunk.startMeters
    return edges.mapNotNull { edge ->
        val start = at
        at = (at + edge.lengthKilometers * METERS_PER_KILOMETER * scale).coerceAtMost(chunk.endMeters)
        val kind =
            when {
                edge.tunnel -> RoadStructureKind.TUNNEL
                edge.bridge -> RoadStructureKind.BRIDGE
                else -> null
            }
        kind?.let { RoadStructure(it, start, at, edge.names.firstOrNull { name -> !ROAD_REF.matches(name.trim()) }?.trim()) }
    }
}

/** Joins pieces of one structure (across edges and chunks), then keeps the long ones, in route order. */
internal fun mergeStructures(pieces: List<RoadStructure>): List<RoadStructure> {
    val merged = mutableListOf<RoadStructure>()
    for (piece in pieces.sortedBy { it.startMeters }) {
        val last = merged.lastOrNull()
        if (last != null && last.joins(piece)) {
            merged[merged.lastIndex] = last.copy(endMeters = maxOf(last.endMeters, piece.endMeters), name = last.name ?: piece.name)
        } else {
            merged += piece
        }
    }
    return merged.filter { it.lengthMeters >= if (it.kind == RoadStructureKind.BRIDGE) MIN_BRIDGE_METERS else MIN_TUNNEL_METERS }
}

private fun RoadStructure.joins(next: RoadStructure) =
    kind == next.kind && next.startMeters - endMeters <= MERGE_GAP_METERS && (name == null || next.name == null || name == next.name)
