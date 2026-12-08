// Atmosphere gradient stops from docs/design/TOKENS.md §3: ARGB hex literals are the definition, not magic numbers
// (narrow scope, ADR-0005). docs/design/contrast.py owns the values; ColorTokensTest keeps this file in step.
@file:Suppress("MagicNumber")

package com.mobile.skwirl.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.mobile.skwirl.core.designsystem.icon.WeatherIconType

/**
 * The hero sky mood (VISUAL_DIRECTION.md §3.1). [UNKNOWN] is also used for no data, loading, error and empty states:
 * we never show a weather mood we do not have.
 */
enum class Atmosphere {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    RAIN,
    SNOW,
    THUNDERSTORM,
    UNKNOWN,
    ;

    companion object {
        /** VISUAL_DIRECTION.md §3.1 mapping; null (no data) is [UNKNOWN]. */
        fun of(type: WeatherIconType?): Atmosphere =
            when (type) {
                WeatherIconType.CLEAR -> CLEAR
                WeatherIconType.PARTLY_CLOUDY -> PARTLY_CLOUDY
                WeatherIconType.CLOUDY -> CLOUDY
                WeatherIconType.FOG -> FOG
                WeatherIconType.DRIZZLE, WeatherIconType.RAIN, WeatherIconType.FREEZING_RAIN, WeatherIconType.SHOWERS -> RAIN
                WeatherIconType.SNOW -> SNOW
                WeatherIconType.THUNDERSTORM -> THUNDERSTORM
                WeatherIconType.UNKNOWN, null -> UNKNOWN
            }
    }
}

/**
 * Day or night at the hero's valid time. The feature layer decides it from sunrise and sunset and falls back to [DAY]
 * when either is missing (VISUAL_DIRECTION.md §3.1). The theme picks the foreground, the daypart only picks the hue.
 */
enum class Daypart { DAY, NIGHT }

/**
 * One verified atmosphere: a vertical gradient `top` (0) → `mid` (0.55) → `bottom` (1, always `background`) and an
 * optional radial [glow] in the top end corner. Only `SkwirlColors.heroOn*` and `heroAccent` may be drawn on it.
 */
@Immutable
data class AtmosphereColors(
    val top: Color,
    val mid: Color,
    val bottom: Color,
    val glow: Color?,
)

/** All 16 atmospheres (8 conditions × day/night) of one theme. Read through `SkwirlTheme.colors.atmospheres`. */
@Immutable
class AtmospherePalette internal constructor(
    private val background: Color,
    private val stops: Map<Pair<Atmosphere, Daypart>, Stops>,
) {
    init {
        require(stops.size == Atmosphere.entries.size * Daypart.entries.size) { "Every atmosphere needs day and night stops" }
    }

    operator fun get(
        atmosphere: Atmosphere,
        daypart: Daypart,
    ): AtmosphereColors {
        val stop = stops.getValue(atmosphere to daypart)
        return AtmosphereColors(top = stop.top, mid = stop.mid, bottom = background, glow = stop.glow)
    }

    override fun equals(other: Any?): Boolean = other is AtmospherePalette && background == other.background && stops == other.stops

    override fun hashCode(): Int = 31 * background.hashCode() + stops.hashCode()

    internal data class Stops(
        val top: Color,
        val mid: Color,
        val glow: Color? = null,
    )
}

private infix fun Atmosphere.at(daypart: Daypart) = this to daypart

internal val LightAtmospheres =
    AtmospherePalette(
        background = Color(0xFFF8F9FC),
        stops =
            mapOf(
                Atmosphere.CLEAR at Daypart.DAY to AtmospherePalette.Stops(Color(0xFFA6CFF4), Color(0xFFD5E8F8), Color(0xFFFFE2B5)),
                Atmosphere.CLEAR at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFFBCC1E8), Color(0xFFDEE0F3), Color(0xFFE9E6FB)),
                Atmosphere.PARTLY_CLOUDY at Daypart.DAY to
                    AtmospherePalette.Stops(Color(0xFFB6CEE6), Color(0xFFDBE5F0), Color(0xFFFBE6C8)),
                Atmosphere.PARTLY_CLOUDY at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFFC2C5DE), Color(0xFFE0E2EE)),
                Atmosphere.CLOUDY at Daypart.DAY to AtmospherePalette.Stops(Color(0xFFC4CBD5), Color(0xFFE1E5EB)),
                Atmosphere.CLOUDY at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFFC7CAD7), Color(0xFFE2E4EB)),
                Atmosphere.FOG at Daypart.DAY to AtmospherePalette.Stops(Color(0xFFD6D8DB), Color(0xFFE9EAEC)),
                Atmosphere.FOG at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFFD2D3DA), Color(0xFFE6E7EB)),
                Atmosphere.RAIN at Daypart.DAY to AtmospherePalette.Stops(Color(0xFFAFC0D3), Color(0xFFD7DFE9)),
                Atmosphere.RAIN at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFFB3BAD2), Color(0xFFD9DCE9)),
                Atmosphere.SNOW at Daypart.DAY to AtmospherePalette.Stops(Color(0xFFDAE5F2), Color(0xFFEDF2F8)),
                Atmosphere.SNOW at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFFD3D8EB), Color(0xFFE8EAF4)),
                Atmosphere.THUNDERSTORM at Daypart.DAY to AtmospherePalette.Stops(Color(0xFFBAB3D0), Color(0xFFDCD9E8)),
                Atmosphere.THUNDERSTORM at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFFB4ACCD), Color(0xFFD9D5E7)),
                Atmosphere.UNKNOWN at Daypart.DAY to AtmospherePalette.Stops(Color(0xFFE0E4EC), Color(0xFFECEEF3)),
                Atmosphere.UNKNOWN at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFFE0E4EC), Color(0xFFECEEF3)),
            ),
    )

internal val DarkAtmospheres =
    AtmospherePalette(
        background = Color(0xFF0F131A),
        stops =
            mapOf(
                Atmosphere.CLEAR at Daypart.DAY to AtmospherePalette.Stops(Color(0xFF163E6B), Color(0xFF132E4B), Color(0xFF215287)),
                Atmosphere.CLEAR at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFF151B42), Color(0xFF11162E), Color(0xFF2A3060)),
                Atmosphere.PARTLY_CLOUDY at Daypart.DAY to
                    AtmospherePalette.Stops(Color(0xFF24425F), Color(0xFF172B40), Color(0xFF2A4C6D)),
                Atmosphere.PARTLY_CLOUDY at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFF1C2241), Color(0xFF141A2F)),
                Atmosphere.CLOUDY at Daypart.DAY to AtmospherePalette.Stops(Color(0xFF2E3946), Color(0xFF1D252F)),
                Atmosphere.CLOUDY at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFF20242F), Color(0xFF171B24)),
                Atmosphere.FOG at Daypart.DAY to AtmospherePalette.Stops(Color(0xFF363B42), Color(0xFF23272D)),
                Atmosphere.FOG at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFF25282E), Color(0xFF1A1D23)),
                Atmosphere.RAIN at Daypart.DAY to AtmospherePalette.Stops(Color(0xFF1F3651), Color(0xFF152438)),
                Atmosphere.RAIN at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFF16223B), Color(0xFF11192B)),
                Atmosphere.SNOW at Daypart.DAY to AtmospherePalette.Stops(Color(0xFF2F4962), Color(0xFF1E3042)),
                Atmosphere.SNOW at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFF202B42), Color(0xFF171F30)),
                Atmosphere.THUNDERSTORM at Daypart.DAY to AtmospherePalette.Stops(Color(0xFF352E52), Color(0xFF221D36)),
                Atmosphere.THUNDERSTORM at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFF241B3D), Color(0xFF19142B)),
                Atmosphere.UNKNOWN at Daypart.DAY to AtmospherePalette.Stops(Color(0xFF30353F), Color(0xFF1B2029)),
                Atmosphere.UNKNOWN at Daypart.NIGHT to AtmospherePalette.Stops(Color(0xFF30353F), Color(0xFF1B2029)),
            ),
    )
