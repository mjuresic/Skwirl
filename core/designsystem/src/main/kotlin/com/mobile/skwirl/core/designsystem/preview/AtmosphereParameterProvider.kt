// Atmosphere previews: every condition × day/night in light and dark, plus the hero with the sheet in context at
// 200 % font and compact/expanded widths (Skwirl multi-preview annotations are allow-listed in detekt.yml).
package com.mobile.skwirl.core.designsystem.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.mobile.skwirl.core.designsystem.theme.Atmosphere
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

/** All 16 atmospheres (8 conditions × day/night). */
internal class AtmosphereParameterProvider : PreviewParameterProvider<Pair<Atmosphere, Daypart>> {
    override val values: Sequence<Pair<Atmosphere, Daypart>> =
        Atmosphere.entries.asSequence().flatMap { atmosphere -> Daypart.entries.map { atmosphere to it } }

    override fun getDisplayName(index: Int): String {
        val (atmosphere, daypart) = values.elementAt(index)
        return "${atmosphere.name.lowercase()} ${daypart.name.lowercase()}"
    }
}

@PreviewSkwirlThemes
@Composable
private fun AtmospherePreview(
    @PreviewParameter(AtmosphereParameterProvider::class) sky: Pair<Atmosphere, Daypart>,
) {
    // Previews never animate: the glow is shown at rest.
    SkwirlTheme(reduceMotion = true) { AtmosphereHeroSample(atmosphere = sky.first, daypart = sky.second) }
}

@PreviewSkwirl
@Composable
private fun AtmosphereInContextPreview() {
    SkwirlTheme(reduceMotion = true) { AtmosphereInContextSample(atmosphere = Atmosphere.PARTLY_CLOUDY, daypart = Daypart.DAY) }
}

@PreviewSkwirlThemes
@Composable
private fun AtmosphereInContextNightPreview() {
    SkwirlTheme(reduceMotion = true) { AtmosphereInContextSample(atmosphere = Atmosphere.CLEAR, daypart = Daypart.NIGHT) }
}
