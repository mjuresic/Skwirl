package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.domain.journey.JourneyInputs
import java.time.Instant
import java.time.ZoneId

object JourneyPresets {
    fun krkToZagreb(departure: Instant): JourneyInputs {
        val (origin, destination) = DemoRoute.KRK_ZAGREB.points
        return JourneyInputs(origin, destination, emptyList(), departure, ZoneId.of("Europe/Zagreb"))
    }
}
