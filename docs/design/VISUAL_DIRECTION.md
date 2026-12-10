# Skwirl visual direction v2 — Weather home

Implementation input for **W-009** (Weather dashboard) and the W-006 component refinements. It replaces the visual layer
of D-003 for the Weather home. The information architecture, states, copy and accessibility rules in
[SCREENS.md §1](SCREENS.md#1-weather-home) stay as they are. Colour values and contrast results:
[TOKENS.md §3](TOKENS.md#3-colour-values-and-computed-contrast) (owned by [contrast.py](contrast.py)). SPEC §2.4/§2.5/§5.3
win on conflict. Nothing here has been checked on a device yet. The critic checks it in §7.

**Problem being fixed:** v1 was correct but generic: system font, `displayLarge` 57 sp, flat grey screen, chip-row hourly,
tile cards that look like a Material sample. v2 keeps every rule and gives the screen an identity.

## 0. References (Mobbin, 2026-12-08)

Mobbin MCP: 8 calls (`search_screens` ×7, `search_flows` ×1), platform `ios` (no Android weather results in v1 either),
no errors, nothing written to Mobbin. We take patterns from these, never pixels or assets. v1 references keep their IDs in
[DESIGN_RESEARCH.md](../DESIGN_RESEARCH.md).

| Ref | Observed | Skwirl decision |
|---|---|---|
| V2-1 [Weather (Apple), clear](https://mobbin.com/screens/19c0e840-fd25-46f0-beca-25889871bc2d?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) · [cloudy](https://mobbin.com/screens/facfb5a0-be47-4083-8b61-fbe53602f7d5?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | The background changes with the condition, the layout stays the same; one very large light numeral | **Adopt** condition-driven atmosphere and the oversized light numeral. **Reject** photo/animated sky and translucent modules over it, because contrast changes with the image (v1 H1) |
| V2-2 [Weather (Apple), conditions chart](https://mobbin.com/screens/335be652-e03b-4a91-80e1-ae72054d2139?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Temperature curve with a gradient fill, a "now" divider, H/L points, a row of condition icons over the hours | **Adopt** curve + soft fill + now marker + icon row aligned to hours. **Reject** y-axis grid and past hours (we start at now) |
| V2-3 [Weather (Apple), precipitation](https://mobbin.com/screens/a6dd6990-f26c-4f16-94db-a3989077b343?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) · [chance chart](https://mobbin.com/screens/5187aa71-c7ee-465e-ad2d-234e052eea6a?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Precipitation is drawn as bars, apart from the temperature chart | **Adopt** a precipitation bar band under the curve, never overlapping it |
| V2-4 [(Not Boring) Weather, temp](https://mobbin.com/screens/2f5d6c68-0085-4a81-b708-3754398d677f?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) · [hourly](https://mobbin.com/screens/71546f48-9288-440e-ae74-d39a2d23b38a?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | A characterful display numeral gives the brand; label/value table underneath | **Adopt** a distinctive display face for numerals. **Reject** 3D type and the drag scrubber (v1 R3, motor access) |
| V2-5 [Oura](https://mobbin.com/screens/b4bc9e73-f29d-495e-8ff1-9cb625020ac3?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Serif display headline + sans data; a lower sheet rises over the atmospheric top | **Adopt** serif-display / sans-text pairing and one sheet layered over the atmosphere. **Reject** the photo background |
| V2-6 [Bevel](https://mobbin.com/screens/70391296-e949-458c-aa02-d4d0dd63df76?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | A first-class light theme: white modules on a pale ground, big numerals, sparse accent | **Adopt** a white sheet over a tinted ground for light theme |
| V2-7 [Google Health (Fitbit)](https://mobbin.com/screens/f45c9a47-adc4-46ee-a451-c0ab8a934c06?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Dark tiles: small label above a large value, tonal layering on a near-black ground | **Adopt** label-over-big-value tile hierarchy and tone-based dark elevation. **Reject** a tile per metric for the whole screen |
| V2-8 [Tide Guide, wind chart (dark)](https://mobbin.com/screens/a382643d-0daf-4896-93c7-898c65a10a9f?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Dark-mode chart with gradient fill; day/night icons aligned above columns | **Adopt** column-aligned icon row; dark fill fades to the surface |
| V2-9 [Lumy](https://mobbin.com/screens/491f5781-df9b-46ea-86ec-fb258a83d369?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Deep gradient sky; accent-coloured numeral and values | **Adopt** a single accent touch on the hero (the degree glyph). **Reject** accent on every value (weak hierarchy) |
| V2-10 [Weather (Apple), home flow](https://mobbin.com/flows/12da8b28-46f9-4c8a-bee4-d741282a0b09?tab=screens&utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | 10-day bars coloured by a temperature gradient | **Reject** the temperature-coloured gradient: colour would add a meaning we do not define. Bars stay single acorn on a shared scale (v1 D1) |
| V2-11 [Garmin Connect](https://mobbin.com/screens/99ec915b-326d-432e-9e0b-914a7e4f3123?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | A ring or gauge per metric in identical cards | **Reject**: this is the generic dashboard look we are leaving |

## 1. Identity

Skwirl should feel like a **field notebook for the sky**: warm, editorial and calm, built for someone about to head out.
You recognise it by five things. (1) **Fraunces numerals**: the temperature is set in a light, soft serif at 112 sp,
aligned to the start like a magazine cover, and its degree glyph is acorn. (2) **Atmosphere**: a quiet condition ×
day/night gradient tints the top of the screen and fades into the page. It is never a photo and never sits behind small
data. (3) **Two colour meanings only**: acorn always means temperature (degree, curve, range bars) and blue always means
precipitation. Hazard colours stay reserved for hazards. (4) **One sheet, not a card wall**: a single white (dark-ink in
dark theme) sheet rises over the sky and holds the data. Sections are divided by space and serif headings. (5) **The
squirrel is a guide, not decoration** (V-001, owner brief 2026-12-09): the official mascot stands on the sheet's top
edge beside the hero, in a pose chosen by the weather, with one short line in a speech bubble. It never covers values,
steps aside for large text, and appears on welcome and empty states (`docs/design/mascot/README.md`).

## 2. Typography

| Family | Use | Licence (verified 2026-12-08) | Source |
|---|---|---|---|
| **Fraunces** (Undercase Type, Phaedra Charles, Flavia Zimbardi), variable `SOFT 0–100`, `WONK 0–1`, `opsz 9–144`, `wght 100–900` | Hero numeral, tile values, place name, section headings, state titles | SIL OFL 1.1, **no Reserved Font Name** (copyright line in `OFL.txt`), so subsetting/instancing is allowed without renaming | `google/fonts` `ofl/fraunces/` (`METADATA.pb`: license "OFL", subsets latin, latin-ext, vietnamese); upstream github.com/undercasetype/Fraunces |
| **Inter** (Rasmus Andersson), variable `opsz 14–32`, `wght 100–900` | All other text and every data column (`tnum`) | SIL OFL 1.1, no Reserved Font Name | `google/fonts` `ofl/inter/` (license "OFL", subsets incl. latin, latin-ext); features `tnum`, `case`, `ss01`, `cv01–cv11` per rsms.me/inter |

Why these two: Fraunces' soft, slightly old-style forms make the warm, slightly crafted note that the acorn brand needs.
At `opsz 144` with `SOFT 100` the large numerals look rounded and friendly rather than formal. Inter is a robust,
screen-tuned sans with true tabular figures, so data stays neutral and aligned. latin-ext covers the Croatian diacritics
č ć đ š ž.

**Packaging (decided):** **bundle**, do not use downloadable fonts. The Google Fonts provider needs Play Services, loads
asynchronously (a fallback flash and layout shift on the hero), cannot set the `SOFT`/`WONK` axes, and the core app must
work offline and without Google services.
- Files: `core/designsystem/src/main/res/font/skwirl_fraunces.ttf` (from `Fraunces[SOFT,WONK,opsz,wght].ttf`, upright
  only) and `skwirl_inter.ttf` (from `Inter[opsz,wght].ttf`). Subset with `pyftsubset` to Basic Latin + Latin-1 + Latin
  Extended-A + `° − – — · … ’ ↗`, keeping all layout features (`--layout-features='*'`). Source sizes are 360,440 B and
  876,576 B (HTTP `content-length` from GitHub). Target ≤ 450 KB for both together; W-009 records the measured sizes.
- Pin the `google/fonts` commit SHA, add both fonts with their `OFL.txt` to `docs/DEPENDENCY_AUDIT.md`, and list them in
  the in-app open-source notices (W-018).
- Compose: one `Font(R.font.skwirl_fraunces, weight, variationSettings = FontVariation.Settings(FontVariation.weight(w),
  FontVariation.Setting("opsz", o), FontVariation.Setting("SOFT", s), FontVariation.Setting("WONK", 0f)))` per role in
  TOKENS §5 (resource variable fonts need API 26+; minSdk 33). If an axis does not render on the API 33 emulator, fall
  back to static instances made with `fontTools.varLib.instancer`, same files, same role table.

**Roles:** the table in [TOKENS.md §5](TOKENS.md#5-type-v2) is the contract. In short:

| Tier | Style | Sizes |
|---|---|---|
| Hero numeral | Fraunces Light 300, opsz 144, SOFT 100, tracking −0.03 em | 112 sp compact, 136 sp medium/expanded |
| Display headings | Fraunces SemiBold 600 (place 24 sp, sections 20 sp); tile values Fraunces 400 28 sp | — |
| Text | Inter 400/500/600, 12–20 sp | `heroCondition` 20, body 16/14, provenance 12 |
| Data | Inter 600/500 with `tnum` | chart values 15, axis 12 |

Numeral rules: negative temperatures use U+2212 "−" (spoken "minus"). The hero shows `18°` without the unit letter, and
the unit appears in the feels-like line ("Feels like 16°C") and in the spoken hero node. Hero and tile values use
proportional Fraunces figures; anything that lines up in a column (day lows/highs, chart labels, %) uses Inter `tnum`.
No all-caps labels, no letter-spaced eyebrow text.

## 3. Colour and atmosphere

### 3.1 Atmosphere mapping

| `WeatherIconType` | Atmosphere | | `WeatherIconType` | Atmosphere |
|---|---|---|---|---|
| CLEAR | `clear` | | DRIZZLE, RAIN, FREEZING_RAIN, SHOWERS | `rain` |
| PARTLY_CLOUDY | `partlyCloudy` | | SNOW | `snow` |
| CLOUDY | `cloudy` | | THUNDERSTORM | `thunderstorm` |
| FOG | `fog` | | UNKNOWN, no data, loading, error | `unknown` |

- **Daypart**: night when the hero's valid instant is before today's `sunrise` or after `sunset` (the place's
  `DailyForecast`). If either is missing (polar day/night, partial data), use day. It is a pure function in the feature
  layer, unit-tested at both boundaries. There is no `is_day` field in our data.
- **The theme picks the foreground, the daypart picks the hue.** Light theme always uses pale tints with dark ink
  (night = periwinkle/lilac, not black). Dark theme always uses deep, saturated tones with warm-white text (clear day =
  deep azure, clear night = indigo, storm = violet). So dark mode is a separate palette, not an inversion, and status-bar
  icon colour follows the theme only.

### 3.2 Geometry and drawing

- The atmosphere box starts at y = 0 (edge-to-edge, behind the status bar and the transparent app bar). It ends **48 dp
  below the top edge of the sheet**, so the sheet's rounded corners show against tint. Its height follows the content (the
  hero grows at 200 % font and the gradient grows with it).
- `Brush.verticalGradient(0f to top, 0.55f to mid, 1f to background)` and, where a glow exists (clear day/night, partly
  cloudy day), `Brush.radialGradient(listOf(glow, glow.copy(alpha = 0f)), center = (0.85 w, 0), radius = 0.7 w)`. The glow is
  mirrored in RTL. **Never `Color.Transparent` as the end stop**: Android interpolates unpremultiplied, so a transparent
  black end darkens the halo outside the verified colours.
- Values: TOKENS §3 "Atmosphere gradient stops". `contrast.py` samples 25 points along every segment (top→mid,
  mid→background, glow→each), because sRGB interpolation can dip below both end stops. Lowest results (light / dark):
  `heroOn` 8.23 / 7.23, `heroOnVariant` 4.98 / 5.11, `heroAccent` 3.14 / 4.69 (dark minima after the W-021 cool-glow change). All 16 atmospheres pass.
- Allowed on the atmosphere: `heroOn` (temperature, condition, feels-like, H/L, place, app bar icons; text ≥ 4.5),
  `heroOnVariant` (local time, provenance; ≥ 4.5), `heroAccent` = `primary` (degree glyph, focus rings; ≥ 3). Status
  banners sit on it as solid containers. **Nothing else** goes on the atmosphere: no chart, no range bar, no
  onSurfaceVariant text.
- On place or condition change the atmosphere crossfades (`motionStandard`; instant with reduced motion). No parallax.
  Besides the one-off glow settle (MOTION.md lead decision, `motionSettle`), the only motion is the V-001 weather scene
  (MOTION.md §11): one play of under 5 s per place or condition, then a still sky, never with reduced motion.

### 3.3 Surface layering (tone, not shadow or translucency)

| Layer | Light | Dark | Notes |
|---|---|---|---|
| Ground | `background` #F8F9FC | `background` #0F131A | Bottom gradient stop; rail and expanded list-pane ground |
| Atmosphere | gradient | gradient | Hero only |
| Sheet | `sheet` #FFFFFF | `sheet` #171B23 | One layer, 28 dp top corners; dark adds a 1 dp `sheetEdge` top hairline as a lit edge |
| Tile | `tile` #F2F4F8 | `tile` #262A34 | Detail tiles only |
| Banner | `secondaryContainer` / `errorContainer` | same | On the atmosphere, solid |

No blur. No alpha behind any text. The only alpha in the screen is the decorative chart fill (§6). The scrolled app bar
becomes solid `surfaceContainer`, and its content crossfades from `heroOn` to `onSurface` (`motionStandard`).

### 3.4 Accent rules

> V-004: the accent called "acorn" in this document is now **persimmon**, a vivid red-orange that replaces the brown
> light-mode acorn (`docs/design/TOKENS.md`). The rules below are unchanged and apply to the persimmon accent.

- Acorn (`primary`, `chartTempLine`, `rangeFill`) appears as the degree glyph, the hourly curve, the range bars, the "Now"
  label, focus rings and one filled primary button per screen (empty/error states). Apart from the data visualisation, at
  most two acorn elements are visible at once.
- Never use acorn for hazard, stale/offline status, large fills behind text, or links in body copy (links use `primary`
  text only in the attribution line).
- Blue (`chartPrecipBar`, `tertiary`) is only for precipitation.

## 4. Weather home composition

Values in dp. Margins: 16 compact, 24 medium/expanded. The scroll is one column; the atmosphere and sheet scroll with it.

### 4.1 Compact (< 600 dp), content state

```text
┌──────────────────────────────────────────┐ ◄ atmosphere from y=0 (behind status bar)
│ 9:41                              ▾ ▴ ▮  │ status bar, icons follow theme
│ Split ▾                      ☆   ⟳   ⋮   │ app bar 64, transparent. Place: headlineSmall heroOn
│                                          │ 8
│ [ banner, only when needed: 16 radius ]  │ solid container, 16 padding; then 16
│ 14:20 · Mon 7 Dec                        │ bodyMedium heroOnVariant
│                                          │ 4
│ 18°                              ┌────┐  │ heroNumeral 112 sp heroOn; "°" heroAccent
│                                  │ ◐  │  │ condition icon 64, heroOn, centred on numeral
│                                  └────┘  │
│ Partly cloudy                            │ 4 · heroCondition heroOn
│ Feels like 16°C · H 21° · L 12°          │ 4 · bodyLarge heroOn, wraps at " · "
│                                          │ 16
│ Forecast for 14:00 · Retrieved 12:10 ·   │ bodySmall heroOnVariant
│ Open-Meteo                               │ 32
│╭────────────────────────────────────────╮│ ◄ sheet, 28 top radius; atmosphere continues 48 under it
││ Next 24 hours            View as list  ││ 24 top · titleLarge · text button (48 target)
││ Highest chance of precipitation:       ││ 4 · bodyMedium onSurfaceVariant
││ 60% at 17:00.                          ││ 16
││ Now   15:00 16:00 17:00 18:00 19:0│    ││ chartAxis; "Now" primary 600
││  ◐     ◐     ☁     ☂     ☂     ☂       ││ icons 24
││ 18°   18°   17°   15°   14°   1│       ││ chartValue onSurface
││  ◉━━━━━━━━━━━╮                         ││ curve band 64; now marker on the first point
││               ╰━━━━━━━━━━━━━━━━        ││ (fill fades to sheet)
││  ▁     ▂     ▄     █     ▆     ▃       ││ precip band 28
││ 10%   20%   40%   60%   50%   30%      ││ chartAxis tertiary
││                                        ││ 32
││ 7 days                                 ││ titleLarge, 8
││ Today ◐  💧10%   12° ━━███◉███━━ 21°   ││ rows 56; 1 dp chartGrid dividers between rows
││ Tue   ☂  💧60%   11° ━████━━━━━━ 17°   ││
││ Wed   ☁  💧 —     —  ─────────── —     ││ missing: no bar, "—"
││ …                                      ││ 32
││ Details                                ││ titleLarge, 12
││ ╭────────────────╮ ╭────────────────╮  ││ tiles: 20 radius, 16 padding, 12 gutter, min h 112
││ │ 💧 Humidity     │ │ ≋ Wind          │  ││ 20 icon + labelMedium onSurfaceVariant
││ │ 62%            │ │ 14 km/h        │  ││ 8 · headlineMedium value + titleMedium unit
││ │                │ │ Gusts 31 km/h  │  ││ 4 · bodyMedium onSurfaceVariant
││ ╰────────────────╯ ╰────────────────╯  ││ 12
││ ╭────────────────╮ ╭────────────────╮  ││
││ │ Visibility     │ │ Sunrise  07:20 │  ││
││ │ 10 km (14:00)  │ │ Sunset   16:14 │  ││
││ ╰────────────────╯ ╰────────────────╯  ││ 24
││ Weather data by Open-Meteo.com ↗       ││ bodySmall; link in primary; 48 target
│╰────────────────────────────────────────╯│ 48 + navigation inset
│      ● Weather           ○ Journey       │ navigation bar, surfaceContainer
└──────────────────────────────────────────┘
```

- Hero is **start-aligned** (not centred). The numeral's top sits 4 dp under the local-time line. The 64 dp icon is
  end-aligned and centred vertically on the numeral's cap height. At `largeFont` the icon moves to the start, above the
  condition (TOKENS §9).
- Loading (no cache): atmosphere `unknown`; the hero shows the place and the text "Loading forecast" in `heroOnVariant`
  (no skeleton blocks on the atmosphere). The sheet shows static skeletons in `tile` colour, `extraSmall` radius: 5 hour
  columns and 7 day rows.
- Error or offline without cache: atmosphere `unknown`, an `ErrorRetry` block centred on the sheet.
- Empty (no place yet): atmosphere `unknown` with the welcome block on the sheet. We do not show a weather mood for a place
  we do not have.

### 4.2 Medium (600–839 dp)

```text
┌────┬──────────────────────────────────────────────────────┐
│rail│  (atmosphere, full width of content area)            │
│on  │  Split ▾                                ☆   ⟳   ⋮    │
│bg  │  14:20 · Mon 7 Dec                                   │
│    │  18°                         ◐ Partly cloudy         │ numeral 136 sp start;
│    │                              Feels like 16°C         │ right stack bottom-aligned to the
│    │                              H 21° · L 12°           │ numeral baseline, 24 gap
│    │  Forecast for 14:00 · Retrieved 12:10 · Open-Meteo   │
│    │ ╭─────────── sheet, max 640 centred ───────────────╮ │
│    │ │ Next 24 hours · curve strip (≈10 columns visible) │ │
│    │ │ 7 days                                            │ │
│    │ │ Details (2 columns)                               │ │
└────┴─┴───────────────────────────────────────────────────┴─┘
```

### 4.3 Expanded (≥ 840 dp)

```text
┌────┬────────────────────┬──────────────────────────────────────────────────────┐
│rail│ Places  (pane 360, │ (atmosphere inside the forecast pane only)           │
│    │ surfaceContainerLow│ Split                               ☆   ⟳   ⋮        │
│    │ ground, 16 radius) │ 14:20 · Mon 7 Dec                                    │
│    │ [Search for place] │ 18°                      ◐ Partly cloudy             │
│    │ ▸ Split   18°  ◐   │                          Feels like 16°C · H 21° L 12°│
│    │   Zagreb   9°  ☂   │ Forecast for 14:00 · Retrieved 12:10 · Open-Meteo    │
│    │                    │ ╭ sheet ───────────────────────────────────────────╮ │
│    │                    │ │ Next 24 hours — curve strip, full width          │ │
│    │                    │ │ 7 days            │ Details                      │ │
│    │                    │ │ (rows)            │ (2×2 tiles)                  │ │
└────┴────────────────────┴─┴───────────────────┴──────────────────────────────┴─┘
```

- "7 days" and "Details" sit side by side only if each column is ≥ 360 dp (otherwise stack), as SCREENS §1.2 says. The
  gap is 24.
- The selected saved place uses a `secondaryContainer` row (16 radius), a filled leading indicator and selected
  semantics, so the selection does not rely on colour.

## 5. W-006 component refinements

Icon system, used everywhere: 24 dp grid; **1.75 dp stroke** (today 1.8; redraw only if touched), round caps and joins,
2 dp optical padding, outline only (filled only for a selected navigation item). Add **night variants**:
`ds_ic_weather_clear_night` (crescent) and `ds_ic_weather_partly_cloudy_night` (crescent and cloud). The night atmosphere
needs them, and today a sun shows at night. Same provenance rules (ICONS.md).

| Component | Change |
|---|---|
| **HazardBadge** | Shape `full` (pill), not 8 dp. Padding 12 end, 8 start, 6 vertical; min height 32 visual (48 touch only if interactive). Icon 20, gap 6, word `labelLarge` 600. "Some data missing" moves to a second line in `labelMedium`; the badge becomes a 16-radius rounded rect when it wraps. Keep the 1 dp accent border and container colours |
| **StatTile** | Fill `tile` (was `surfaceContainerLow` in both themes). Shape `largeIncreased` 20 (was 12). Padding 16 (was 12). Min height 112. Header row: 20 dp icon `onSurfaceVariant` + label `labelMedium`. Value in Fraunces `headlineMedium` 28 sp with the unit as a separate span in Inter `titleMedium` `onSurfaceVariant` ("14" + " km/h"). Spacing 8 between label and value, 4 between value and supporting. No border, no shadow. Semantics unchanged (one merged node) |
| **StaleBanner / StatusBanner** | Shape `large` 16 (was 12). Padding 16 on all sides (bottom was 8). Title `titleMedium` 600. When width ≥ 360 dp and not `largeFont`, the action sits trailing on the title row; otherwise it stays below, end-aligned. Colours, live region and one-banner rule unchanged. On the atmosphere it is a solid container with 16 dp side margins |
| **SectionHeader** | Fraunces `titleLarge` 20/26 600 `onSurface` (was Inter-ish `titleMedium` 16). Optional trailing action slot (e.g. "View as list"), baseline-aligned. Layout spacing: 32 above (from the previous section), 12 below. No divider, no all-caps. Heading semantics unchanged |
| **TemperatureRangeBar** | Track **4 dp** (was 8) in `rangeTrack`, fully rounded; fill stays **8 dp** `rangeFill`, so the fill reads as a pill sitting on a hairline. The contrast pairs are unchanged and now also verified on `sheet`. Marker 16 ring / 10 core unchanged. Composable height stays 16 (marker). Min width 80; the day row gives it all remaining width |
| **ErrorRetry** | Centred column, max width 360. Illustration slot 96 dp (mascot after B-2; until then a 48 dp outline icon centred in a 96 dp `tile` circle). Title Fraunces `headlineSmall`, body `bodyLarge` `onSurfaceVariant`, primary action a **filled** acorn button ("Retry"), secondary a text button. Spacing 16 / 8 / 24 / 8. Lives on the sheet, not on the atmosphere |

New for W-009 (feature module unless reused): `AtmosphereBackground(atmosphere, daypart)`, `ContentSheet`,
`HourlyCurveStrip`, `DayRow`, `HeroBlock`. Add `SkwirlColors.hero*`, `sheet`, `tile`, `sheetEdge`, `chart*`, the
atmosphere table and the type roles to the design system, and extend `ColorTokensTest` to the new tables.

## 6. Data visualisation

### 6.1 Hourly curve strip (replaces the chip strip; "View as list" stays)

- **Structure:** a `Row` in `horizontalScroll` with 24 fixed columns (not lazy, so one `drawBehind` canvas spans the row).
  Column width 56 dp minimum; it grows with its widest label at large font scale, and all columns share the widest width.
  Content padding 16 on both ends; the clipped next column signals scroll (v1 R1).
- **Column, top to bottom:** hour label `chartAxis` (16) · 8 · icon 24 · 8 · value label area 20 · **curve band 64** ·
  8 · **precipitation band 28** · 4 · % label `chartAxis` (16). About 196 dp in total.
- **Curve:** one point per hour at the column centre. y-scale is the min…max of the 24 values; if the range is under
  4 °C, widen it to 4 °C around the midpoint so small changes do not look dramatic. Smoothing is **monotone cubic
  (Fritsch–Carlson)**, so the line never overshoots a forecast value. Stroke 2.5 dp `chartTempLine`, round cap and join.
- **Fill:** a vertical gradient under the line, from `chartTempLine` at alpha 0.20 to alpha 0 at the band bottom.
  Decorative; this is the only alpha on the screen.
- **Labels:** each temperature sits in `chartValue` `onSurface`, centred 6 dp above its point (value area 20 dp, so labels
  never cross the line). Every hour is labelled; nothing is hover- or drag-only.
- **Now marker:** on the first point, a 16 dp `sheet` ring around a 10 dp `rangeMarkerCore` dot (same as the range-bar
  marker). Its hour label reads "Now" in `primary` 600.
- **Day boundary:** a 1 dp `chartGrid` vertical rule through both bands before the first hour after midnight; its label is
  "Tomorrow" over "00:00" (two lines; the label row grows for the whole strip).
- **Precipitation bars:** 12 dp wide, 4 dp top radius, square on a 1 dp `chartGrid` baseline. Height is p % of 28 dp,
  with at least 2 dp for 1–4 %. 0 % draws no bar (the baseline shows) and the label reads "0%". `chartPrecipBar`; the label
  is `tertiary` (`onSurfaceVariant` for 0 %).
- **Missing hour:** break the path (`moveTo`), no fill under the gap, no bar, labels "—", icon UNKNOWN. Never interpolate
  across a gap.
- **Accessibility:** the canvas has no semantics. Each column is one merged node with the SCREENS §1.5 text ("16:00,
  overcast, 17 degrees Celsius, 40 percent chance of precipitation"). The summary line comes before the strip. Keyboard or
  D-pad focus scrolls the column into view and draws a 3 dp `primary` focus ring (12 radius) around it. "View as list"
  stays; list is the default at `largeFont`. No information exists only in the curve's shape.

### 6.2 Daily range rows

- Row 56 dp min, 16 side padding (the sheet's), 1 dp `chartGrid` divider between rows (not after the last).
- Columns: day 64 (bodyLarge; "Today" 600) · icon 24 + 12 · precipitation 52, end-aligned (16 dp droplet + bodyMedium
  `tnum` `tertiary`) · 12 · low 36, end-aligned (bodyLarge `tnum` `onSurfaceVariant`) · 12 · **bar, flex, min 80** · 12 ·
  high 36, start-aligned (bodyLarge 600 `tnum` `onSurface`). Both temperatures pass 4.5:1: the low is a different weight,
  not a dimmed colour.
- The shared scale, today's marker and the missing-value rules stay as in SCREENS §1.3. At `largeFont`, or when the bar
  would be under 80 dp, use the two-line layout (TOKENS §9).

### 6.3 Precipitation probability everywhere

It is always a number with "%" and a droplet glyph or word, and its colour is only a reinforcement: hourly bar + label,
daily value, summary sentence. 0 % is shown and missing is "—" (SCREENS §1.3).

## 7. Critic checklist (emulator screenshots: compact light/dark, API 33 + 36, 200 % font, expanded)

Do:
- [ ] Within 1 s of glancing you can tell the temperature, then the condition, then whether it rains later (numeral ≫
      condition ≫ curve), even at arm's length.
- [ ] The atmosphere matches the condition and daypart (clear night looks different from clear day in **both** themes).
- [ ] The hero numeral is Fraunces (soft serif), start-aligned, with an acorn degree glyph. Section headings are serif and
      all other text is Inter.
- [ ] Data sits on one sheet. Sections are separated by space and headings. Only detail tiles and the banner have their
      own containers.
- [ ] The hourly curve is smooth with no overshoot, every hour carries its value label, there is a now marker, and the
      precipitation bars sit in their own band.
- [ ] Day lows and highs line up as tabular columns, the bars share one scale, and the track is a hairline under the
      thicker acorn fill.
- [ ] Dark theme: deep hue-shifted atmosphere, warm-white text, sheet lighter than the ground, hairline top edge.
- [ ] Light theme looks equally finished: white sheet over a tinted sky, dark ink text, dark status-bar icons.
- [ ] 200 % font: nothing clipped or overlapping, the hero stacks, hourly opens as a list, day rows go to two lines, tiles
      go to one column, the numeral stays on one line.
- [ ] Every state in SCREENS §1.4 keeps its look: loading skeleton static, banner solid, error block on the sheet.

Don't:
- [ ] No default Material card stack, no identical cards per section, no outlined boxes around sections.
- [ ] No photo, blur or translucency. No looping or lasting sky motion; the V-001 weather scene plays once for under 5 s
  and never with reduced motion. No text over a gradient other than `hero*` roles.
- [ ] No chart, range bar or `onSurfaceVariant` text on the atmosphere.
- [ ] No all-caps eyebrow labels, no ellipsised values, no system Roboto anywhere on the dashboard.
- [ ] No colour-only meaning: H/L in words, precipitation in numbers, the now marker labelled "Now".
- [ ] Hazard colours do not appear on the Weather home (except a HazardBadge, which P0 does not show). Acorn is never
      used for status.
- [ ] Dark mode is not a simple inversion of light (compare atmosphere hues).
- [ ] The mascot never overlaps values or actions; it sits beside the hero, on welcome and on empty states only (V-001).

## 8. Decisions and deviations (lead: record in PROGRESS "Decisions")

1. **TOKENS v1 "no gradients behind data" is narrowed:** the hero may sit on a verified atmosphere gradient. SPEC §2.4
   ("avoid unnecessary gradients or excessive glass blur") is respected: the gradient carries the condition, there is no
   blur, and all data below the hero stays on solid surfaces.
2. **v1 R2 (hourly curve) moves from Reject to Adopt for P0:** the curve now decorates the existing per-hour columns and
   nodes. It adds no information of its own and is not the only way to read the values.
3. **System font replaced** with bundled Fraunces + Inter (OFL 1.1). This adds 2 font assets (no Gradle dependency) and
   needs audit + notice entries.
4. **Hero shows `18°`;** the unit is in the feels-like line and in speech (SCREENS §1.1 wireframe updated).
5. **Existing colour values unchanged** (52 tokens, `ColorTokensTest` stays green). New colours are in separate TOKENS
   tables until W-009 adds them to Kotlin.
6. **Range track 4 dp, fill 8 dp** (was 8/8). The contrast values are unchanged.

**W-021 amendments (2026-12-08, after independent visual critique):** dark clear-day/partly-cloudy-day glows are cool
azure (`#215287`, `#2A4C6D`) instead of warm amber; StatTile unit is Inter 500 15 sp in `onSurfaceVariant`; StatusBanner
action sits on the title row from a 360 dp window (stacked at large font); a busy disabled action shows "Refreshing…".

**V-001 amendments (2026-12-09, owner brief "Autonomous Visual Engineering & Delivery"):** the owner approved the
official mascot sheets and asked for it on the dashboard and states, which supersedes "squirrel ≤ 64 dp, empty/error
only". The hero mascot is 140 dp (compact) or 184 dp (wider), weather-aware, and has a localized remark bubble (solid
`sheet` fill, `onSurface` text, so the bubble does not break the "only `hero*` on the atmosphere" rule). The owner also
asked for weather animation (rain, snow, wind and leaves, clouds, sun), which supersedes "no particles or animated sky"
and pulls the X-004 sky motion into V-001 as native Canvas, with no dependency. To keep the hero legible it plays once,
for under 5 s, and is drawn in `heroOnVariant`, white and `heroAccent` at reduced alpha (MOTION.md §11).
