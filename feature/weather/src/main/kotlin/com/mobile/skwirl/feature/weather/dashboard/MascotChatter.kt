package com.mobile.skwirl.feature.weather.dashboard

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.mobile.skwirl.feature.weather.R
import kotlinx.coroutines.delay

/**
 * V-003 easter egg: tapping the dashboard mascot. The first taps get a reply each. The [PARTY_AT_TAP]th starts a short
 * act: a few lines in turn, [CHATTER_PARTY_STEP_MILLIS] each, while the mascot spins once. Then it goes back to its
 * weather remark. Without another tap within [CHATTER_RESET_MILLIS], a reply gives way to the weather remark again.
 */
@Stable
internal class MascotChatter(
    taps: Int,
    step: Int,
) {
    /** Taps so far in this round; [PARTY_AT_TAP] or more while the act plays. */
    var taps by mutableIntStateOf(taps)
        private set

    /** The act's current line, while it plays. */
    var step by mutableIntStateOf(step)
        internal set

    val partying: Boolean get() = taps >= PARTY_AT_TAP

    /** The line to show instead of the weather remark, or null for the weather remark. */
    @get:StringRes
    val lineRes: Int? get() = chatterLineRes(taps, step)

    /** A tap on the mascot. Ignored while the act plays, so it always plays to the end. */
    fun tap() {
        if (!partying) taps++
    }

    internal fun reset() {
        taps = 0
        step = 0
    }

    companion object {
        val Saver: Saver<MascotChatter, Any> =
            listSaver(save = { listOf(it.taps, it.step) }, restore = { MascotChatter(taps = it[0], step = it[1]) })
    }
}

/** The line for [taps] taps and act [step]; null means the weather remark. */
@StringRes
internal fun chatterLineRes(
    taps: Int,
    step: Int,
): Int? =
    when {
        taps <= 0 -> null
        taps < PARTY_AT_TAP -> TAP_LINES[(taps - 1).coerceAtMost(TAP_LINES.lastIndex)]
        else -> PARTY_LINES.getOrNull(step)
    }

/**
 * The chatter for the place [placeKey]: a new place starts afresh. Taps and the act's progress survive rotation.
 * The timing runs only while the dashboard is composed.
 */
@Composable
internal fun rememberMascotChatter(placeKey: String?): MascotChatter {
    val chatter = rememberSaveable(placeKey, saver = MascotChatter.Saver) { MascotChatter(taps = 0, step = 0) }
    LaunchedEffect(chatter, chatter.taps) {
        if (chatter.partying) {
            while (chatter.step < PARTY_LINES.size) {
                delay(CHATTER_PARTY_STEP_MILLIS)
                chatter.step++
            }
            chatter.reset()
        } else if (chatter.taps > 0) {
            delay(CHATTER_RESET_MILLIS)
            chatter.reset()
        }
    }
    return chatter
}

internal const val PARTY_AT_TAP = 3
internal const val CHATTER_PARTY_STEP_MILLIS = 1_800L
internal const val CHATTER_RESET_MILLIS = 6_000L

private val TAP_LINES = listOf(R.string.weather_mascot_tap_1, R.string.weather_mascot_tap_2)

internal val PARTY_LINES =
    listOf(
        R.string.weather_mascot_party_1,
        R.string.weather_mascot_party_2,
        R.string.weather_mascot_party_3,
        R.string.weather_mascot_party_4,
        R.string.weather_mascot_party_5,
    )
