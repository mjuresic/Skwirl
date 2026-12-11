package com.mobile.skwirl.feature.journey.route

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent

/**
 * Times a ready route plan until its renderer first draws. The view model starts the measurement when the plan is
 * published, so the span covers composition, layout and the first draw; it ends cancelled if the plan is replaced first.
 */
fun interface JourneyMapTiming {
    suspend fun measure(awaitDraw: suspend () -> Unit)
}

/** Reports every draw of the route renderer; the receiver ignores all but the first per plan. */
internal fun Modifier.journeyMapDraw(onDraw: (() -> Unit)?): Modifier =
    if (onDraw == null) {
        this
    } else {
        this.drawWithContent {
            drawContent()
            onDraw()
        }
    }
