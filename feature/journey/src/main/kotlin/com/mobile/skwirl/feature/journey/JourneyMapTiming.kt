package com.mobile.skwirl.feature.journey

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import kotlinx.coroutines.CompletableDeferred

/** Times the visible route renderer until its first draw, or until it leaves composition. */
fun interface JourneyMapTiming {
    suspend fun measure(awaitDraw: suspend () -> Unit)
}

internal class JourneyMapDraw(
    val timing: JourneyMapTiming,
) {
    val firstDraw = CompletableDeferred<Unit>()
}

@Composable
internal fun journeyMapDrawModifier(mapDraw: JourneyMapDraw?): Modifier {
    if (mapDraw == null) return Modifier
    LaunchedEffect(mapDraw) {
        if (!mapDraw.firstDraw.isCompleted) {
            mapDraw.timing.measure { mapDraw.firstDraw.await() }
        }
    }
    return Modifier.drawWithContent {
        drawContent()
        if (!mapDraw.firstDraw.isCompleted) mapDraw.firstDraw.complete(Unit)
    }
}
