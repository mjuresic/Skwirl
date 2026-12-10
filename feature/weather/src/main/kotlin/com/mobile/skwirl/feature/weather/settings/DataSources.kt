package com.mobile.skwirl.feature.weather.settings

import androidx.compose.runtime.Composable
import com.mobile.skwirl.feature.weather.R

internal const val OPEN_METEO_URL = "https://open-meteo.com/"
internal const val CC_BY_URL = "https://creativecommons.org/licenses/by/4.0/"
internal const val GEONAMES_URL = "https://www.geonames.org/"
internal const val OSM_COPYRIGHT_URL = "https://www.openstreetmap.org/copyright"
internal const val MAPBOX_ATTRIBUTION_URL = "https://www.mapbox.com/about/maps/"
internal const val FIX_THE_MAP_URL = "https://www.openstreetmap.org/fixthemap"
internal const val OFL_URL = "https://openfontlicense.org/"

/**
 * The Data sources page (V-013): the credits the data and font licences ask for, then what each service receives
 * (SPEC §9). The on-screen map, route and bridge credits stay next to their data as well.
 *
 * @param reports whether this build can send crash and performance reports, and so whether Firebase is listed.
 */
@Composable
internal fun DataSources(
    reports: Boolean,
    onOpen: (String) -> Unit,
) {
    SettingsHeading(R.string.settings_credits)
    InfoRow(R.string.settings_source_weather_title, R.string.settings_source_weather)
    LinkRow(R.string.settings_link_open_meteo, OPEN_METEO_URL, onOpen)
    LinkRow(R.string.settings_link_licence, CC_BY_URL, onOpen)
    InfoRow(R.string.settings_source_search_title, R.string.settings_source_search)
    LinkRow(R.string.settings_link_geonames, GEONAMES_URL, onOpen)
    InfoRow(R.string.settings_source_map_title, R.string.settings_source_map)
    LinkRow(R.string.settings_link_osm_copyright, OSM_COPYRIGHT_URL, onOpen)
    InfoRow(R.string.settings_source_routes_title, R.string.settings_source_routes)
    LinkRow(R.string.settings_link_mapbox, MAPBOX_ATTRIBUTION_URL, onOpen)
    InfoRow(R.string.settings_source_structures_title, R.string.settings_source_structures)
    LinkRow(R.string.settings_link_fix_the_map, FIX_THE_MAP_URL, onOpen)
    InfoRow(R.string.settings_source_geocoder_title, R.string.settings_source_geocoder)
    InfoRow(R.string.settings_source_fonts_title, R.string.settings_source_fonts)
    LinkRow(R.string.settings_link_ofl, OFL_URL, onOpen)

    SettingsHeading(R.string.settings_receives)
    InfoRow(R.string.settings_receives_forecast_title, R.string.settings_receives_forecast)
    InfoRow(R.string.settings_receives_zone_title, R.string.settings_receives_zone)
    InfoRow(R.string.settings_receives_search_title, R.string.settings_receives_search)
    InfoRow(R.string.settings_receives_geocoder_title, R.string.settings_receives_geocoder)
    InfoRow(R.string.settings_receives_journey_title, R.string.settings_receives_journey)
    if (reports) InfoRow(R.string.settings_receives_reports_title, R.string.settings_receives_reports)
    InfoRow(R.string.settings_stored_title, R.string.settings_stored)
}
