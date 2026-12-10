package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.location.ReverseGeocoder
import com.mobile.skwirl.core.domain.location.coarsened
import com.mobile.skwirl.core.domain.place.Coordinates
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The town nearest to a point on the route, for "near Delnice" instead of "km 50" (V-011). Lookups run one at a time,
 * at about 1 km resolution ([coarsened]: nothing finer is sent), and each name is remembered, so planning the same
 * road again or picking another departure asks the geocoder nothing. A failed lookup is not remembered: offline, the
 * checkpoint keeps its distance and the next plan tries again.
 */
class RouteTowns(
    private val geocoder: ReverseGeocoder,
    private val capacity: Int = DEFAULT_CAPACITY,
) {
    private val lock = Mutex()
    private val names =
        object : LinkedHashMap<Coordinates, String>(capacity, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Coordinates, String>?) = size > capacity
        }

    /** Only a real locality counts: a county or a country is no help on the road. */
    suspend fun townAt(point: RoutePoint): String? {
        val key = point.coarsened()
        return lock.withLock {
            names[key] ?: geocoder.nameAt(key)?.locality?.also { names[key] = it }
        }
    }

    private companion object {
        const val DEFAULT_CAPACITY = 512
        const val LOAD_FACTOR = 0.75f
    }
}
