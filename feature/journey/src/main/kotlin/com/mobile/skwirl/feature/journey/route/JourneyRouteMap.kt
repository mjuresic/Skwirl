package com.mobile.skwirl.feature.journey.route

import android.content.Context
import android.graphics.RectF
import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.feature.journey.PlanningState
import com.mobile.skwirl.feature.journey.R
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource

/** Renders the route map for a ready plan; the planner falls back to the schematic in tests and previews. */
internal typealias RouteMapContent = @Composable (
    ready: PlanningState.Ready,
    labels: List<String>,
    select: (Long) -> Unit,
    onDraw: (() -> Unit)?,
    modifier: Modifier,
) -> Unit

/**
 * A keyless MapLibre map on OpenFreeMap tiles (ADR-0014) with the route coloured by hazard and a dot per checkpoint.
 * Gestures are off so the page scrolls over it; a tap on a dot selects that checkpoint. If the style cannot load
 * (offline, server down), the route is drawn on a plain background instead. Credits are in the caption below it.
 */
@Composable
internal fun JourneyRouteMap(
    ready: PlanningState.Ready,
    labels: List<String>,
    select: (Long) -> Unit,
    onDraw: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val route = ready.plan.providedRoute.route
    // Selecting a checkpoint or a town label arriving only redraws the dots; the line is built once per route and zones.
    val zones = ready.evaluation.zones
    val line = remember(route, zones) { routeMapLine(route, zones) }
    val dots =
        remember(ready.evaluation, ready.selectedCheckpointId, labels) {
            checkpointJson(ready.evaluation, ready.selectedCheckpointId, labels)
        }
    val dark = SkwirlTheme.colors.sheet.luminance() < HALF
    val palette = MapPalette(dark, SkwirlTheme.colors.sheet)
    val padding = with(LocalDensity.current) { MAP_PADDING_DP * density }.toInt()
    val context = LocalContext.current
    val holder = remember { RouteMapHolder(createMapView(context)) }
    val currentSelect by rememberUpdatedState(select)
    val currentDraw by rememberUpdatedState(onDraw)

    MapLifecycle(holder.view)
    DisposableEffect(holder) {
        holder.view.addOnDidFinishRenderingFrameListener { fully, _, _ -> if (fully) currentDraw?.invoke() }
        holder.view.getMapAsync { map ->
            holder.map = map
            map.addOnMapClickListener { latLng ->
                val point = map.projection.toScreenLocation(latLng)
                val slop = TAP_SLOP_DP * holder.view.resources.displayMetrics.density
                map
                    .queryRenderedFeatures(RectF(point.x - slop, point.y - slop, point.x + slop, point.y + slop), DOTS)
                    .firstNotNullOfOrNull { it.getStringProperty("id")?.toLongOrNull() }
                    ?.let(currentSelect)
                true
            }
        }
        onDispose { }
    }
    LaunchedEffect(holder, palette) { holder.loadStyle(palette) }
    LaunchedEffect(holder, line, padding) { holder.showLine(line, padding) }
    LaunchedEffect(holder, dots) { holder.showDots(dots) }

    Box(modifier) {
        AndroidView(factory = { holder.view }, modifier = Modifier.matchParentSize())
        if (holder.basemapMissing) {
            Text(
                text = stringResource(R.string.journey_map_basemap_unavailable),
                style = SkwirlTheme.typography.labelMedium,
                color = SkwirlTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(SkwirlTheme.spacing.space2)
                        .background(SkwirlTheme.colors.sheet, RoundedCornerShape(SkwirlTheme.spacing.space2))
                        .padding(horizontal = SkwirlTheme.spacing.space2, vertical = SkwirlTheme.spacing.space1),
            )
        }
    }
}

private fun createMapView(context: Context): MapView {
    MapLibre.getInstance(context)
    val options =
        MapLibreMapOptions
            .createFromAttributes(context)
            .textureMode(true)
            .attributionEnabled(false)
            .logoEnabled(false)
            .compassEnabled(false)
            .scrollGesturesEnabled(false)
            .zoomGesturesEnabled(false)
            .doubleTapGesturesEnabled(false)
            .rotateGesturesEnabled(false)
            .tiltGesturesEnabled(false)
    return MapView(context, options).apply {
        onCreate(Bundle())
        // The caption under the map and the checkpoint strip carry everything the map shows. MapLibre's own English
        // description talks about gestures that are off here, so it goes too.
        importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        contentDescription = null
        isFocusable = false
    }
}

/** Forwards the host lifecycle to the map view and destroys it when it leaves composition. */
@Composable
private fun MapLifecycle(view: MapView) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, view) {
        var started = false
        var resumed = false
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> view.onStart().also { started = true }
                    Lifecycle.Event.ON_RESUME -> view.onResume().also { resumed = true }
                    Lifecycle.Event.ON_PAUSE -> view.onPause().also { resumed = false }
                    Lifecycle.Event.ON_STOP -> view.onStop().also { started = false }
                    else -> Unit
                }
            }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (resumed) view.onPause()
            if (started) view.onStop()
            view.onDestroy()
        }
    }
}

private data class MapPalette(
    val dark: Boolean,
    val background: Color,
) {
    val styleUrl: String get() = if (dark) DARK_STYLE else LIGHT_STYLE
}

/** Holds the native map across recompositions; every call runs on the main thread. */
private class RouteMapHolder(
    val view: MapView,
) {
    var map: MapLibreMap? = null
    private var style: Style? = null
    private var line: RouteMapLine? = null
    private var dots: String? = null
    private var padding = 0
    private var fitted: RouteMapBounds? = null
    private var failedOver = false

    /** The tiles' style could not load, so the route is drawn on a plain background; the map says so. */
    var basemapMissing by mutableStateOf(false)
        private set

    init {
        view.addOnDidFailLoadingMapListener { _ ->
            val palette = palette ?: return@addOnDidFailLoadingMapListener
            if (!failedOver) {
                failedOver = true
                basemapMissing = true
                apply(Style.Builder().fromJson(blankStyle(palette.background)), palette)
            }
        }
    }

    private var palette: MapPalette? = null

    fun loadStyle(palette: MapPalette) {
        this.palette = palette
        failedOver = false
        basemapMissing = false
        apply(Style.Builder().fromUri(palette.styleUrl), palette)
    }

    private fun apply(
        builder: Style.Builder,
        palette: MapPalette,
    ) {
        view.getMapAsync { map ->
            this.map = map
            style = null
            map.setStyle(builder) { loaded ->
                // The offline fallback style has no glyphs, so it draws the dots without labels.
                addRouteLayers(loaded, palette.dark, labels = !failedOver)
                style = loaded
                line?.let { refreshLine(loaded, it) }
                dots?.let { loaded.getSourceAs<GeoJsonSource>(DOT_SOURCE)?.setGeoJson(it) }
            }
        }
    }

    fun showLine(
        line: RouteMapLine,
        padding: Int,
    ) {
        this.line = line
        this.padding = padding
        style?.let { refreshLine(it, line) }
    }

    fun showDots(dots: String) {
        this.dots = dots
        style?.getSourceAs<GeoJsonSource>(DOT_SOURCE)?.setGeoJson(dots)
    }

    private fun refreshLine(
        style: Style,
        line: RouteMapLine,
    ) {
        style.getSourceAs<GeoJsonSource>(LINE_SOURCE)?.setGeoJson(line.json)
        val map = map ?: return
        if (fitted != line.bounds) {
            // Fit once per route; a new departure time or selection must not move the camera.
            fitted = line.bounds
            view.post {
                // Bounds from corners, not from points: `east` may be past 180° for a route across the antimeridian.
                val bounds = LatLngBounds.from(line.bounds.north, line.bounds.east, line.bounds.south, line.bounds.west)
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding))
            }
        }
    }
}

private fun addRouteLayers(
    style: Style,
    dark: Boolean,
    labels: Boolean,
) {
    style.addSource(GeoJsonSource(LINE_SOURCE, EMPTY))
    style.addSource(GeoJsonSource(DOT_SOURCE, EMPTY))
    val casing = if (dark) MAP_DARK_INK else 0xFF2A2D33.toInt()
    style.addLayer(
        LineLayer(CASING, LINE_SOURCE).withProperties(
            PropertyFactory.lineColor(Expression.color(casing)),
            PropertyFactory.lineWidth(CASING_WIDTH),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        LineLayer(LINE, LINE_SOURCE).withProperties(
            PropertyFactory.lineColor(severityColor()),
            PropertyFactory.lineWidth(LINE_WIDTH),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    val selected = Expression.eq(Expression.get("selected"), true)
    style.addLayer(
        CircleLayer(DOTS, DOT_SOURCE).withProperties(
            PropertyFactory.circleColor(severityColor()),
            PropertyFactory.circleRadius(
                Expression.switchCase(
                    selected,
                    Expression.literal(SELECTED_RADIUS),
                    Expression.eq(Expression.get("place"), true),
                    Expression.literal(END_RADIUS),
                    Expression.literal(DOT_RADIUS),
                ),
            ),
            PropertyFactory.circleStrokeColor(if (dark) MAP_DARK_INK else android.graphics.Color.WHITE),
            PropertyFactory.circleStrokeWidth(
                Expression.switchCase(selected, Expression.literal(SELECTED_STROKE), Expression.literal(DOT_STROKE)),
            ),
        ),
    )
    if (labels) addLabelLayer(style, dark, selected)
}

/** Place names and temperatures beside the dots; places and the selection win collisions, others drop out. */
private fun addLabelLayer(
    style: Style,
    dark: Boolean,
    selected: Expression,
) {
    val place = Expression.eq(Expression.get("place"), true)
    style.addLayer(
        SymbolLayer(LABELS, DOT_SOURCE)
            .withFilter(Expression.neq(Expression.get("label"), ""))
            .withProperties(
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textFont(arrayOf(LABEL_FONT)),
                PropertyFactory.textSize(
                    Expression.switchCase(place, Expression.literal(PLACE_TEXT_SIZE), Expression.literal(TEXT_SIZE)),
                ),
                PropertyFactory.textColor(if (dark) android.graphics.Color.WHITE else LABEL_INK),
                PropertyFactory.textHaloColor(if (dark) MAP_DARK_INK else android.graphics.Color.WHITE),
                PropertyFactory.textHaloWidth(LABEL_HALO),
                PropertyFactory.textVariableAnchor(
                    arrayOf(Property.TEXT_ANCHOR_LEFT, Property.TEXT_ANCHOR_RIGHT, Property.TEXT_ANCHOR_TOP, Property.TEXT_ANCHOR_BOTTOM),
                ),
                PropertyFactory.textRadialOffset(LABEL_OFFSET),
                PropertyFactory.symbolSortKey(
                    Expression.switchCase(
                        selected,
                        Expression.literal(0f),
                        place,
                        Expression.literal(1f),
                        Expression.literal(2f),
                    ),
                ),
            ),
    )
}

/** Vivid map-only hues: the casing gives them contrast on both light and dark tiles. */
private fun severityColor(): Expression =
    Expression.match(
        Expression.get("severity"),
        Expression.color(UNKNOWN_HUE),
        Expression.stop(Severity.LOW.name, Expression.color(LOW_HUE)),
        Expression.stop(Severity.CAUTION.name, Expression.color(CAUTION_HUE)),
        Expression.stop(Severity.HIGH.name, Expression.color(HIGH_HUE)),
    )

private fun blankStyle(background: Color): String {
    val hex = String.format(java.util.Locale.ROOT, "#%06X", background.toArgb() and RGB_MASK)
    return """{"version":8,"sources":{},"layers":[{"id":"background","type":"background","paint":{"background-color":"$hex"}}]}"""
}

private const val LIGHT_STYLE = "https://tiles.openfreemap.org/styles/positron"
private const val DARK_STYLE = "https://tiles.openfreemap.org/styles/dark"
private const val EMPTY = """{"type":"FeatureCollection","features":[]}"""
private const val LINE_SOURCE = "skwirl-route"
private const val DOT_SOURCE = "skwirl-checkpoints"
private const val CASING = "skwirl-route-casing"
private const val LINE = "skwirl-route-line"
private const val DOTS = "skwirl-checkpoint-dots"
private const val LABELS = "skwirl-checkpoint-labels"
private const val LABEL_FONT = "Noto Sans Bold"
private const val LABEL_INK = 0xFF1B1B1F.toInt()
private const val MAP_DARK_INK = 0xFF0E1013.toInt()
private const val TEXT_SIZE = 11f
private const val PLACE_TEXT_SIZE = 13f
private const val LABEL_HALO = 1.5f
private const val LABEL_OFFSET = 0.9f
private const val LOW_HUE = 0xFF1FA391.toInt()
private const val CAUTION_HUE = 0xFFF2B300.toInt()
private const val HIGH_HUE = 0xFFE5383B.toInt()
private const val UNKNOWN_HUE = 0xFF9A93B5.toInt()
private const val RGB_MASK = 0xFFFFFF
private const val CASING_WIDTH = 8f
private const val LINE_WIDTH = 5f
private const val DOT_RADIUS = 4.5f
private const val END_RADIUS = 6.5f
private const val SELECTED_RADIUS = 9f
private const val DOT_STROKE = 1.5f
private const val SELECTED_STROKE = 3f
private const val MAP_PADDING_DP = 28f
private const val TAP_SLOP_DP = 18f
private const val HALF = 0.5f
