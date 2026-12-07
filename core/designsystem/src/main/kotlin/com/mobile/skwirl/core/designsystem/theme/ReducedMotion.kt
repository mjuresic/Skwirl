package com.mobile.skwirl.core.designsystem.theme

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/** The system "remove animations" setting is reported as an animator duration scale of exactly 0. */
fun isReducedMotion(animatorDurationScale: Float): Boolean = animatorDurationScale == 0f

private fun ContentResolver.animatorDurationScale(): Float = Settings.Global.getFloat(this, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

/**
 * Whether the system asks for reduced motion, updated while composed. Always false in previews.
 *
 * Test seam: `SkwirlTheme(reduceMotion = …)` takes the value directly, so UI tests need no system setting. An in-app
 * "Reduce motion" setting combines with this one: `reduceMotion = userSetting || rememberSystemReducedMotion()`.
 */
@Composable
fun rememberSystemReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return false
    val resolver = LocalContext.current.contentResolver
    var scale by remember(resolver) { mutableFloatStateOf(resolver.animatorDurationScale()) }
    DisposableEffect(resolver) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    scale = resolver.animatorDurationScale()
                }
            }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        // Catches a change made between the first read and the registration.
        scale = resolver.animatorDurationScale()
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return isReducedMotion(scale)
}
