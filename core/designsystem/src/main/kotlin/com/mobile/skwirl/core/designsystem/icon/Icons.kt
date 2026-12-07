package com.mobile.skwirl.core.designsystem.icon

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.mobile.skwirl.core.designsystem.R

/**
 * Weather artwork categories. Local to the design system so it does not depend on domain types; features map their
 * condition to one of these. Provenance: docs/design/ICONS.md.
 */
enum class WeatherIconType(
    @param:DrawableRes val drawableRes: Int,
) {
    CLEAR(R.drawable.ds_ic_weather_clear),
    PARTLY_CLOUDY(R.drawable.ds_ic_weather_partly_cloudy),
    CLOUDY(R.drawable.ds_ic_weather_cloudy),
    FOG(R.drawable.ds_ic_weather_fog),
    DRIZZLE(R.drawable.ds_ic_weather_drizzle),
    RAIN(R.drawable.ds_ic_weather_rain),
    FREEZING_RAIN(R.drawable.ds_ic_weather_freezing_rain),
    SNOW(R.drawable.ds_ic_weather_snow),
    SHOWERS(R.drawable.ds_ic_weather_showers),
    THUNDERSTORM(R.drawable.ds_ic_weather_thunderstorm),
    UNKNOWN(R.drawable.ds_ic_weather_unknown),
}

/** Non-weather glyphs used by design system components and the dashboard. */
object SkwirlIcons {
    @DrawableRes
    val Droplet: Int = R.drawable.ds_ic_droplet

    @DrawableRes
    val Clock: Int = R.drawable.ds_ic_clock

    @DrawableRes
    val Offline: Int = R.drawable.ds_ic_offline

    @DrawableRes
    val Error: Int = R.drawable.ds_ic_error
}

/**
 * A weather condition icon, 24 dp unless [modifier] sets a size. Decorative by default: the condition must also be
 * written in text next to it (or in the merged node's description). Pass [contentDescription] only where it is not.
 */
@Composable
fun WeatherIcon(
    type: WeatherIconType,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        painter = painterResource(type.drawableRes),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}
