package com.mobile.skwirl.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/** What moves in the sky for a moment when a forecast arrives. The feature decides which (see `weatherSceneFor`). */
enum class WeatherScene {
    NONE,

    /** Slowly turning warm rays around the atmosphere glow (clear or partly cloudy day). */
    SUN,

    /** Twinkling stars (clear night). */
    STARS,

    /** Soft clouds drifting past (overcast, fog, a cloudy night). */
    CLOUDS,

    /** Slanted rain streaks (drizzle, rain, showers, freezing rain). */
    RAIN,

    /** Heavy rain with two short lightning flickers. */
    STORM,

    /** Drifting snowflakes. */
    SNOW,

    /** Wind streaks and tumbling acorn-coloured leaves. */
    WIND,
}

/** [scene] at [intensity] (0..1; more particles, faster wind). */
@Immutable
data class WeatherSceneSpec(
    val scene: WeatherScene,
    val intensity: Float = DEFAULT_INTENSITY,
) {
    companion object {
        const val DEFAULT_INTENSITY = 0.6f
        val None = WeatherSceneSpec(WeatherScene.NONE)
    }
}

/** Length of one scene. Under 5 s, so the moving sky needs no pause control (WCAG 2.2.2), then the sky is still. */
const val WEATHER_SCENE_MILLIS = 4_800
internal const val WEATHER_SCENE_SECONDS = WEATHER_SCENE_MILLIS / 1_000f
private const val FADE_IN_SECONDS = 0.6f
private const val FADE_OUT_SECONDS = 1.4f

/**
 * 0 → 1 → 0 over a scene: a short fade in, a hold, a longer fade out. 0 outside the scene, so the last frame is the
 * plain atmosphere and nothing is left drawn.
 */
internal fun weatherSceneEnvelope(t: Float): Float {
    if (t <= 0f || t >= WEATHER_SCENE_SECONDS) return 0f
    val fadeIn = (t / FADE_IN_SECONDS).coerceAtMost(1f)
    val fadeOut = ((WEATHER_SCENE_SECONDS - t) / FADE_OUT_SECONDS).coerceAtMost(1f)
    return smooth(fadeIn) * smooth(fadeOut)
}

/** Smoothstep `x²(3 − 2x)`, written to keep to the allowed literals. */
private fun smooth(x: Float) = x * x * (1f + 2f * (1f - x))

/**
 * A decorative weather scene over the atmosphere. It plays once for [WEATHER_SCENE_MILLIS] per new [playKey] or scene,
 * then leaves the sky still. It does not replay on rotation or process recreation (the played key is saved), and it
 * pauses with the frame clock when the app is in the background. When the layer leaves the screen part-way, the scene
 * ends and does not resume. It is never drawn under reduced motion. Everything happens in the draw phase over a fixed
 * set of particles, with no allocation or recomposition per frame. No semantics.
 */
@Composable
fun WeatherSceneLayer(
    spec: WeatherSceneSpec,
    playKey: Any?,
    modifier: Modifier = Modifier,
) {
    var visible by remember { mutableStateOf(true) }
    val time = rememberWeatherSceneTime(spec.scene, playKey, play = visible && !SkwirlTheme.motion.reduced)
    WeatherSceneFrame(
        spec = spec,
        timeSeconds = { time.value },
        modifier = modifier.onVisibilityChanged(minFractionVisible = 0f) { visible = it },
    )
}

/**
 * Scene time in seconds: runs `0 → WEATHER_SCENE_SECONDS` once for each new (scene, [playKey]) while [play] holds, and
 * otherwise rests at the end, where nothing is drawn. If [play] turns false part-way, the scene ends. A key that arrives
 * while [play] is false plays once [play] turns true.
 */
@Composable
internal fun rememberWeatherSceneTime(
    scene: WeatherScene,
    playKey: Any?,
    play: Boolean,
): State<Float> {
    val time = remember { Animatable(WEATHER_SCENE_SECONDS) }
    var played by rememberSaveable { mutableStateOf<String?>(null) }
    val token = "${scene.name}|$playKey"
    LaunchedEffect(token, play) {
        if (!play) {
            time.snapTo(WEATHER_SCENE_SECONDS)
        } else if (played != token) {
            played = token
            if (scene != WeatherScene.NONE) {
                time.snapTo(0f)
                time.animateTo(WEATHER_SCENE_SECONDS, tween(WEATHER_SCENE_MILLIS, easing = LinearEasing))
            }
        }
    }
    return time.asState()
}

/**
 * The scene at [timeSeconds] (0..[WEATHER_SCENE_MILLIS] / 1000). Deterministic, the same time draws the same frame, so
 * previews and screenshot fixtures can freeze it; the app uses [WeatherSceneLayer]. Particles are seeded per scene,
 * sized in dp and spread over the whole layer; a sheet drawn above it hides the lower part. Decorative.
 */
@Composable
fun WeatherSceneFrame(
    spec: WeatherSceneSpec,
    timeSeconds: () -> Float,
    modifier: Modifier = Modifier,
) {
    val particles = remember(spec.scene) { WeatherParticles(seed = spec.scene.ordinal) }
    val streak = SkwirlTheme.colors.heroOnVariant
    val accent = SkwirlTheme.colors.heroAccent
    Spacer(
        modifier =
            modifier.clipToBounds().drawWithCache {
                val ink = SceneInk(streak, accent, leaf = leafPath(LEAF_LENGTH_DP.dp.toPx()), cloud = cloudPath())
                onDrawBehind {
                    val t = timeSeconds()
                    val envelope = weatherSceneEnvelope(t)
                    if (envelope > 0f) drawScene(spec, particles, ink, t, envelope)
                }
            },
    )
}

/** Colours and the leaf and cloud shapes, built once per size and theme in `drawWithCache`. */
internal class SceneInk(
    val streak: Color,
    val accent: Color,
    val leaf: Path,
    val cloud: Path,
)

/** Fixed random particle attributes in 0..1, one entry per particle; generated once per scene. */
internal class WeatherParticles(
    seed: Int,
    count: Int = MAX_PARTICLES,
) {
    private val random = Random(seed)
    val x = FloatArray(count) { random.nextFloat() }
    val y = FloatArray(count) { random.nextFloat() }
    val speed = FloatArray(count) { random.nextFloat() }
    val size = FloatArray(count) { random.nextFloat() }
    val phase = FloatArray(count) { random.nextFloat() }
}

internal const val MAX_PARTICLES = 120

/** How many of the particles a scene uses at [intensity]. */
internal fun particleCount(
    min: Int,
    max: Int,
    intensity: Float,
): Int = (min + (max - min) * intensity.coerceIn(0f, 1f)).roundToInt().coerceAtMost(MAX_PARTICLES)

/** The fractional part of [x], for particles that wrap around the layer. */
internal fun fract(x: Float) = x - floor(x)

internal const val TWO_PI = (2 * PI).toFloat()
