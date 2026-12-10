package com.mobile.skwirl

import android.animation.ValueAnimator
import android.app.Activity
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.window.SplashScreenView

/**
 * V-002: the platform splash leaves with a short hop and fade (about 400 ms) instead of a hard cut. It starts only
 * when the first frame is ready, so it adds no wait before content. With animations off (developer option or the
 * accessibility "Remove animations" setting), the splash is removed immediately.
 *
 * [onHandOff] runs as the splash starts to leave: V-005's launch intro starts there, on the same sky.
 */
internal fun Activity.installSplashExit(onHandOff: () -> Unit = {}) {
    splashScreen.setOnExitAnimationListener { view ->
        onHandOff()
        playSplashExit(view)
    }
}

internal fun playSplashExit(view: SplashScreenView) {
    if (!ValueAnimator.areAnimatorsEnabled()) {
        view.remove()
        return
    }
    val hopPx = HOP_DP * view.resources.displayMetrics.density
    view.iconView
        ?.animate()
        ?.translationY(-hopPx)
        ?.scaleX(HOP_SCALE)
        ?.scaleY(HOP_SCALE)
        ?.setDuration(HOP_MS)
        ?.setInterpolator(DecelerateInterpolator())
        ?.start()
    view
        .animate()
        .alpha(0f)
        .setStartDelay(FADE_DELAY_MS)
        .setDuration(FADE_MS)
        .setInterpolator(AccelerateInterpolator())
        .withEndAction(view::remove)
        .start()
}

private const val HOP_DP = 20f
private const val HOP_SCALE = 1.08f
private const val HOP_MS = 220L
private const val FADE_DELAY_MS = 140L
private const val FADE_MS = 260L
