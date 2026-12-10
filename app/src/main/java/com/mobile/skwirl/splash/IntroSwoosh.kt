package com.mobile.skwirl.splash

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path

// Geometry of the launch intro's tail swoosh (V-005): a long curve under the word that ends in a curl.

/** Where the curl ends, to the right of the word: the sparkle twinkles here. */
internal fun swooshTip(layout: IntroLayout): Offset {
    val right = layout.left + layout.wordWidth
    return Offset(right + layout.cap * CURL_X, layout.baseline + layout.cap * CURL_Y)
}

/** The whole swoosh path; the scene draws it on from left to right. */
internal fun swooshPath(layout: IntroLayout): Path {
    val cap = layout.cap
    val left = layout.left
    val right = layout.left + layout.wordWidth
    val y = layout.baseline + cap * SWOOSH_DROP
    val tip = swooshTip(layout)
    return Path().apply {
        moveTo(left - cap * SWOOSH_OVERHANG, y - cap * SWOOSH_LIFT)
        cubicTo(
            left + layout.wordWidth * PULL_LEFT,
            y + cap * SWOOSH_SAG,
            right - layout.wordWidth * PULL_RIGHT,
            y + cap * SWOOSH_SAG,
            right,
            y,
        )
        quadraticTo(right + cap * CURL_REACH, y - cap * CURL_RISE, tip.x, tip.y)
    }
}

// Fractions of the cap height.
private const val SWOOSH_DROP = 0.42f
private const val SWOOSH_OVERHANG = 0.3f
private const val SWOOSH_LIFT = 0.18f
private const val SWOOSH_SAG = 0.28f
private const val CURL_REACH = 0.55f
private const val CURL_RISE = 0.6f
private const val CURL_X = 0.35f
private const val CURL_Y = -0.12f

// Fractions of the word width: where the curve pulls from each end.
private const val PULL_LEFT = 0.3f
private const val PULL_RIGHT = 0.25f
