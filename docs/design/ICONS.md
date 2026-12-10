# Icon provenance (W-006)

Every drawable below is **original Skwirl artwork**, drawn for this repository during W-006 with AI assistance (Claude):
24 × 24 viewport, stroked outline paths written as vector XML. Nothing was copied or traced from an icon library,
competitor app or stock set, and there is no third-party licence or attribution to carry.

Location: `core/designsystem/src/main/res/drawable/`. Colour comes from the call site (tint); the `#FF000000` stroke in
the files is only a mask.

## Weather conditions (`WeatherIconType`)

| Type | File | Shape |
|---|---|---|
| `CLEAR` | `ds_ic_weather_clear.xml` | Sun with eight rays |
| `PARTLY_CLOUDY` | `ds_ic_weather_partly_cloudy.xml` | Sun above a small cloud |
| `CLOUDY` | `ds_ic_weather_cloudy.xml` | Cloud |
| `FOG` | `ds_ic_weather_fog.xml` | Cloud over two level lines |
| `DRIZZLE` | `ds_ic_weather_drizzle.xml` | Cloud over dots |
| `RAIN` | `ds_ic_weather_rain.xml` | Cloud over three slanted lines |
| `FREEZING_RAIN` | `ds_ic_weather_freezing_rain.xml` | Cloud, one slanted line and an ice crystal |
| `SNOW` | `ds_ic_weather_snow.xml` | Cloud over two flakes |
| `SHOWERS` | `ds_ic_weather_showers.xml` | Sun, cloud and rain lines |
| `THUNDERSTORM` | `ds_ic_weather_thunderstorm.xml` | Cloud and lightning bolt |
| `UNKNOWN` | `ds_ic_weather_unknown.xml` | Question mark |

### Night variants (W-021)

Original Skwirl artwork drawn for this repository during W-021 with AI assistance (Claude): 24 × 24 viewport, 1.75 dp
stroke (VISUAL_DIRECTION §5), round caps and joins, outline only. Each crescent is two circular arcs computed from an outer
and an inner circle; nothing was copied or traced. `WeatherIconType.drawableFor(Daypart.NIGHT)` and
`WeatherIcon(daypart = …)` select them.

| Type | File | Shape |
|---|---|---|
| `CLEAR` (night) | `ds_ic_weather_clear_night.xml` | Crescent moon (outer r 8.5, opening to the upper right) |
| `PARTLY_CLOUDY` (night) | `ds_ic_weather_partly_cloudy_night.xml` | Small crescent above the partly-cloudy cloud |

Every other type uses its day artwork at night. `SHOWERS` still contains a sun, so at night it is not ideal; a night
variant is deferred (not required by VISUAL_DIRECTION §5).

## Hazard severity (TOKENS.md §2, shapes differ by outline)

Since V-014, risk is shown with `HazardIcon`: a filled sign tinted with the level's accent and a mark punched in its
container colour, always next to the word. The outlined files below remain for places that draw a single tinted icon.

| Level | Filled sign + mark (`HazardIcon`) | Outlined (single tint) | Shape |
|---|---|---|---|
| LOW | `ds_ic_hazard_low_sign.xml` + `_mark` | `ds_ic_hazard_low.xml` | Disc with horizontal bar (no check mark or shield) |
| CAUTION | `ds_ic_hazard_caution_sign.xml` + `_mark` | `ds_ic_hazard_caution.xml` | Triangle with "!" |
| HIGH | `ds_ic_hazard_high_sign.xml` + `_mark` | `ds_ic_hazard_high.xml` | Octagon with "!" |
| UNKNOWN | `ds_ic_hazard_unknown_sign.xml` + `_mark` | `ds_ic_hazard_unknown.xml` | Rounded square with "?" (outlined: dashed circle) |

## Status and data (`SkwirlIcons`)

`ds_ic_droplet.xml` (precipitation), `ds_ic_clock.xml` (out of date), `ds_ic_offline.xml` (struck-through cloud),
`ds_ic_error.xml` (circle with "!").

## Use

Icons are decorative (`contentDescription = null`) because the condition, severity or status is always written next to
them. Add new icons here with their origin; if one is ever taken from a library, record the source, version and licence.

## App navigation icons (W-007)

`app/src/main/res/drawable/ic_nav_weather.xml`, `ic_nav_weather_selected.xml`, `ic_nav_journey.xml`,
`ic_nav_journey_selected.xml`: original vector artwork created for Skwirl (AI-assisted), no third-party source. Decorative:
the navigation label is always visible.

## Dashboard icons (W-009)

`feature/weather/src/main/res/drawable/weather_ic_wind.xml`, `weather_ic_visibility.xml`, `weather_ic_sunrise.xml`,
`weather_ic_refresh.xml`, `weather_ic_acorn.xml`: original 24 dp vectors, 1.75 dp stroke, drawn for Skwirl with AI
assistance (Claude) in W-009; no third-party source. Decorative where a text label is present.

## Search icons (W-011)

`feature/weather/src/main/res/drawable/weather_ic_search.xml`, `weather_ic_back.xml` (auto-mirrored),
`weather_ic_clear.xml`, `weather_ic_chevron_down.xml`, `weather_ic_place.xml`: original 24 dp vectors, 1.75 dp stroke,
round caps, drawn for Skwirl with AI assistance (Claude) in W-011; no third-party source.

## Saved-places icons (W-012)

`feature/weather/src/main/res/drawable/weather_ic_bookmark.xml`, `weather_ic_bookmark_filled.xml`, `weather_ic_check.xml`,
`weather_ic_more.xml` (filled dots): original 24 dp vectors, 1.75 dp stroke, drawn for Skwirl with AI assistance (Claude) in
W-012; no third-party source.

## Location icon (W-013)

`feature/weather/src/main/res/drawable/weather_ic_my_location.xml`: original 24 dp vector, 1.75 dp stroke, drawn for Skwirl
with AI assistance (Claude) in W-013; no third-party source.

## Mascot, launcher and splash (V-001)

The official, owner-approved mascot replaced the provisional D-005 vector mark (`skwirl_mark.xml`,
`ds_ic_skwirl_mascot.xml` and the vector launcher foreground and splash are removed). Sources, the asset pipeline,
the pose rules and where the mascot appears are covered in `docs/design/mascot/README.md`.

- **Launcher.** The adaptive icon is a WebP bust of the Welcome pose (`mipmap-*/ic_launcher_foreground`) on a vector
  sky with a warm glow (`drawable/ic_launcher_background.xml`). The themed icon is a white stencil
  (`mipmap-*/ic_launcher_monochrome`), with the linework, pupils and mouth cut out so the face reads when tinted.
- **Splash.** The same bust and sky are baked into the 192 dp disc of a 288 dp `splash_icon` (no icon background). The
  window background stays `@color/window_background`, so the first frame has no flash and there is no added delay.
- **In app.** `SkwirlMascot(pose, height, progress)` draws a decorative image with no semantics. It has a 300 ms
  entrance (fade and 8 dp rise), a crossfade between poses, and one idle under 5 s per new pose. Reduced motion shows
  the static frame.

## Settings language icons (W-022)

| Drawable | Artwork |
|---|---|
| `weather_flag_hr` | Croatian red, white and blue tricolour with a simplified five-column chequy shield |
| `weather_flag_gb` | Union Flag with counterchanged red saltires |
| `weather_ic_device` | Device outline on the 24 dp grid with a 1.75 dp stroke and round caps |

Hand-authored Skwirl vector XML with Codex assistance. The flags have rounded corners and use their own colours. The
device uses the Settings icon tint. The language names and selection state are announced by the rows.
