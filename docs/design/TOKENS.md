# Skwirl design tokens (D-003, revised by visual direction v2)

Implementation input for W-006 and W-009. Screens that use them: [SCREENS.md](SCREENS.md). Visual intent, composition
and component refinements: [VISUAL_DIRECTION.md](VISUAL_DIRECTION.md). Sources: SPEC §2.4/§2.5,
[DESIGN_RESEARCH.md](../DESIGN_RESEARCH.md) (reference IDs in brackets), [ACCESSIBILITY.md](../ACCESSIBILITY.md).
Ratios below are computed; nothing here has been verified on a device or by a screen reader.

## 1. Colour rules

- **Persimmon accent** (`primary`, `rangeFill`; V-004 replaced the brown acorn with a vivid red-orange taken from the
  mascot's fur) on **ink neutrals** with clear-blue `secondary`/`tertiary` and brighter light skies (§2.4). Still called
  "acorn" in older docs. Light is the reference theme; dark is
  equal in scope. Follow the system theme.
- **Dynamic colour: off.** Wallpaper colours would void the measured pairs and blur hazard meaning.
- **Atmosphere (v2):** the Weather home hero sits on a condition × day/night vertical gradient (§3 "Atmosphere"), which
  fades into `background`. Only `heroOn`, `heroOnVariant` and `heroAccent` may be drawn on it; each is verified at every
  sampled colour of every gradient, glow included. No photos, no blur, no alpha-dimmed text, no new gradient without a
  rerun of `contrast.py`.
- **Everything below the hero** sits on the solid content `sheet`; tiles use `tile`. Both equal existing surfaces, so all
  "all surfaces" pairs apply. No translucency behind data [H1 reject still holds for photo skies].
- **Temperature is acorn, precipitation is blue:** `chartTempLine` (= `primary`) and `rangeFill` for temperature visuals;
  `chartPrecipBar` and `tertiary` for precipitation. Never swap them, never use either for hazard meaning.
- Use only the pairs in §3. No alpha-dimmed text; secondary text is `onSurfaceVariant` [D1 reject].
- Disabled controls keep Material 3 defaults (outside the contrast targets); never use disabled styling for information.
- Status banners: stale/offline use `secondaryContainer`; refresh failure uses `errorContainer`. Banner actions and focus
  rings use the matching on-container colour. Hazard colours are reserved for hazard severity.
- Navigation selection: indicator **and** filled (vs outlined) icon, so it does not depend on colour.
- Focus indicator: 3 dp `primary` outline, 2 dp offset.
- Slider: `primary` active track and thumb; inactive track `surfaceContainerHighest` with a 1 dp `outline` border. The
  selected time is always shown as text.
- No separate high-contrast scheme is defined. Android high-contrast text and system contrast levels are untested.

## 2. Hazard severity

Always **icon + word + colour**, plus at least one reason in lists and alerts [A3]. Icons differ by outline shape.

| Level | Word | Icon shape | Accent / container / on-container | Map line (J-010) |
|---|---|---|---|---|
| LOW | "Low" | circle with horizontal bar | `hazardLow` / `hazardLowContainer` / `onHazardLowContainer` | 4 dp solid |
| CAUTION | "Caution" | triangle with "!" | `hazardCaution*` | 6 dp long dash |
| HIGH | "High" | octagon with "!" | `hazardHigh*` | 8 dp solid with cross ticks |
| UNKNOWN | "Unknown" | dashed circle with "?" | `hazardUnknown*` | 6 dp dotted |

- LOW is teal with a neutral icon: **no check mark, shield, green "OK", or the word "safe"** (§6.4).
- UNKNOWN is never rendered as LOW. A known level with missing inputs adds the text "Some data missing".
- Spoken form: "Forecast risk: Caution. Gusts up to 60 kilometres per hour."
- Badge: container fill, 1 dp accent border, 20 dp icon, `labelLarge` text; wraps, never ellipsises.
- Map lines have a `surface` casing of 2 dp. Contrast of the casing against Mapbox styles is **not measured** (J-010).
- Icons are original or Apache-licensed vectors with recorded provenance (W-006).

## 3. Colour values and computed contrast

Method: WCAG 2.x relative luminance, `(L1 + 0.05) / (L2 + 0.05)`, printed truncated to two decimals. Targets: ≥ 4.5:1
text, ≥ 3:1 graphics and controls (large text is held to 4.5 as well, since the same tokens serve both).

Run from the repository root with `python3 docs/design/contrast.py` (Python 3.15.2, 2026-12-10, exit 0). The block between
the markers is its unedited output. [contrast.py](contrast.py) owns the hex values: change them there, rerun, paste.
The v2 tables ("Visual direction tokens", "Atmosphere …") deliberately use a different row shape: `ColorTokensTest` matches
every 3-column token row against `Color.kt`, so W-009 adds these colours to Kotlin **and** extends that test to them.

<!-- contrast:begin -->

### Token values

| Token | Light | Dark |
|---|---|---|
| `primary` | `#A83B00` | `#FFAA73` |
| `onPrimary` | `#FFFFFF` | `#561D00` |
| `primaryContainer` | `#FFDCC8` | `#842D00` |
| `onPrimaryContainer` | `#3A0F00` | `#FFDCC8` |
| `secondary` | `#3557A0` | `#B3C6FF` |
| `onSecondary` | `#FFFFFF` | `#162C66` |
| `secondaryContainer` | `#DAE4FF` | `#2E4482` |
| `onSecondaryContainer` | `#0B1A40` | `#DAE4FF` |
| `tertiary` | `#005FB8` | `#A2C9FF` |
| `onTertiary` | `#FFFFFF` | `#002F64` |
| `tertiaryContainer` | `#D4E3FF` | `#00468C` |
| `onTertiaryContainer` | `#001B3E` | `#D4E3FF` |
| `error` | `#A8101F` | `#FFB4AB` |
| `onError` | `#FFFFFF` | `#690005` |
| `errorContainer` | `#F9DEDC` | `#93000A` |
| `onErrorContainer` | `#410E0B` | `#FFDAD6` |
| `background` | `#F8F9FC` | `#0F131A` |
| `onBackground` | `#171C26` | `#E2E5EC` |
| `surface` | `#F8F9FC` | `#0F131A` |
| `onSurface` | `#171C26` | `#E2E5EC` |
| `surfaceVariant` | `#E0E4EC` | `#3A4150` |
| `onSurfaceVariant` | `#424A59` | `#C2C8D3` |
| `surfaceDim` | `#D8DBE2` | `#0F131A` |
| `surfaceBright` | `#F8F9FC` | `#353A45` |
| `surfaceContainerLowest` | `#FFFFFF` | `#0A0D13` |
| `surfaceContainerLow` | `#F2F4F8` | `#171B23` |
| `surfaceContainer` | `#ECEEF3` | `#1B2029` |
| `surfaceContainerHigh` | `#E6E9EF` | `#262A34` |
| `surfaceContainerHighest` | `#E0E4EC` | `#30353F` |
| `outline` | `#656D7C` | `#9199A8` |
| `outlineVariant` | `#C2C8D3` | `#424A59` |
| `inverseSurface` | `#2C313B` | `#E2E5EC` |
| `inverseOnSurface` | `#EFF1F6` | `#2C313B` |
| `inversePrimary` | `#FFAA73` | `#A83B00` |
| `surfaceTint` | `#A83B00` | `#FFAA73` |
| `scrim` | `#000000` | `#000000` |
| `hazardLow` | `#00605A` | `#6FD8CE` |
| `hazardLowContainer` | `#C4ECE6` | `#00504A` |
| `onHazardLowContainer` | `#00201E` | `#C4ECE6` |
| `hazardCaution` | `#665200` | `#EBCB45` |
| `hazardCautionContainer` | `#FFE580` | `#524300` |
| `onHazardCautionContainer` | `#201A00` | `#FFE89A` |
| `hazardHigh` | `#A8101F` | `#FFA9A3` |
| `hazardHighContainer` | `#FFDAD7` | `#8C0F1B` |
| `onHazardHighContainer` | `#410006` | `#FFDAD7` |
| `hazardUnknown` | `#565265` | `#C8C2DB` |
| `hazardUnknownContainer` | `#E5E0F2` | `#454154` |
| `onHazardUnknownContainer` | `#1C192B` | `#E5E0F2` |
| `rangeTrack` | `#D3D8E1` | `#69717F` |
| `rangeFill` | `#A83B00` | `#FFCBA8` |
| `rangeMarkerCore` | `#171C26` | `#FFFFFF` |
| `rangeMarkerRing` | `#F8F9FC` | `#0F131A` |

### Required pairs

For multi-background rows the ratio is the lowest across the set; its background is named.

| Foreground | Background | Use | Min | Light | Dark | Result |
|---|---|---|---|---|---|---|
| `onPrimary` | `primary` | text/icon on filled primary | 4.5 | 6.38 | 7.15 | pass |
| `onPrimaryContainer` | `primaryContainer` | text/icon on primary container | 4.5 | 13.07 | 6.92 | pass |
| `onSecondary` | `secondary` | text/icon on filled secondary | 4.5 | 6.94 | 7.84 | pass |
| `onSecondaryContainer` | `secondaryContainer` | text/icon on secondary container | 4.5 | 13.36 | 7.29 | pass |
| `onTertiary` | `tertiary` | text/icon on filled tertiary | 4.5 | 6.30 | 7.75 | pass |
| `onTertiaryContainer` | `tertiaryContainer` | text/icon on tertiary container | 4.5 | 13.23 | 7.19 | pass |
| `onError` | `error` | text/icon on filled error | 4.5 | 7.61 | 7.71 | pass |
| `onErrorContainer` | `errorContainer` | text/icon on error container | 4.5 | 12.77 | 7.23 | pass |
| `onBackground` | `background` | body text | 4.5 | 16.21 | 14.75 | pass |
| `onSurface` | all surfaces | body text, values | 4.5 | 12.31 (surfaceDim) | 8.11 (surfaceVariant) | pass |
| `onSurfaceVariant` | all surfaces | secondary text, icons | 4.5 | 6.43 (surfaceDim) | 6.09 (surfaceVariant) | pass |
| `primary` | all surfaces | text button, link, focus ring, control | 4.5 | 4.60 (surfaceDim) | 5.48 (surfaceVariant) | pass |
| `secondary` | all surfaces | secondary emphasis text | 4.5 | 5.01 (surfaceDim) | 6.06 (surfaceVariant) | pass |
| `tertiary` | all surfaces | precipitation icon and % | 4.5 | 4.55 (surfaceDim) | 6.01 (surfaceVariant) | pass |
| `error` | all surfaces | inline error text | 4.5 | 5.49 (surfaceDim) | 6.02 (surfaceVariant) | pass |
| `outline` | all surfaces | field and control borders | 3.0 | 3.75 (surfaceDim) | 3.57 (surfaceVariant) | pass |
| `inverseOnSurface` | `inverseSurface` | snackbar text | 4.5 | 11.54 | 10.34 | pass |
| `inversePrimary` | `inverseSurface` | snackbar action | 4.5 | 6.98 | 5.06 | pass |
| `hazardLow` | all surfaces | LOW icon, label, badge border | 4.5 | 5.37 (surfaceDim) | 6.03 (surfaceVariant) | pass |
| `hazardLow` | `hazardLowContainer` | LOW icon inside badge | 3.0 | 5.84 | 5.51 | pass |
| `onHazardLowContainer` | `hazardLowContainer` | LOW badge text | 4.5 | 13.45 | 7.33 | pass |
| `hazardCaution` | all surfaces | CAUTION icon, label, badge border | 4.5 | 5.46 (surfaceDim) | 6.41 (surfaceVariant) | pass |
| `hazardCaution` | `hazardCautionContainer` | CAUTION icon inside badge | 3.0 | 6.05 | 6.08 | pass |
| `onHazardCautionContainer` | `hazardCautionContainer` | CAUTION badge text | 4.5 | 13.87 | 7.98 | pass |
| `hazardHigh` | all surfaces | HIGH icon, label, badge border | 4.5 | 5.49 (surfaceDim) | 5.58 (surfaceVariant) | pass |
| `hazardHigh` | `hazardHighContainer` | HIGH icon inside badge | 3.0 | 5.89 | 5.20 | pass |
| `onHazardHighContainer` | `hazardHighContainer` | HIGH badge text | 4.5 | 13.24 | 7.39 | pass |
| `hazardUnknown` | all surfaces | UNKNOWN icon, label, badge border | 4.5 | 5.42 (surfaceDim) | 5.94 (surfaceVariant) | pass |
| `hazardUnknown` | `hazardUnknownContainer` | UNKNOWN icon inside badge | 3.0 | 5.83 | 5.70 | pass |
| `onHazardUnknownContainer` | `hazardUnknownContainer` | UNKNOWN badge text | 4.5 | 13.30 | 7.61 | pass |
| `rangeFill` | `rangeTrack` | bar against track | 3.0 | 4.46 | 3.36 | pass |
| `rangeFill` | `surface` / `surfaceContainerLow` | bar against screen | 3.0 | 5.79 (surfaceContainerLow) | 11.79 (surfaceContainerLow) | pass |
| `rangeMarkerCore` | `rangeMarkerRing` | marker dot inside ring | 3.0 | 16.21 | 18.61 | pass |
| `rangeMarkerRing` | `rangeFill` | marker ring against bar | 3.0 | 6.06 | 12.72 | pass |
| `rangeMarkerCore` | `rangeTrack` | marker dot against track | 3.0 | 11.92 | 4.91 | pass |
| `rangeMarkerCore` | `surface` / `surfaceContainerLow` | marker dot against screen | 3.0 | 15.49 (surfaceContainerLow) | 17.24 (surfaceContainerLow) | pass |
| `rangeFill` | `sheet` | range bar against sheet | 3.0 | 6.38 | 11.79 | pass |
| `rangeMarkerCore` | `sheet` | marker dot against sheet | 3.0 | 17.06 | 17.24 | pass |
| `chartTempLine` | `sheet` | hourly temperature curve | 3.0 | 6.38 | 9.23 | pass |
| `chartPrecipBar` | `sheet` | precipitation probability bar | 3.0 | 4.88 | 8.36 | pass |
| `sheet` | `chartTempLine` | now-marker ring against curve | 3.0 | 6.38 | 9.23 | pass |

"All surfaces" = `background`, `surface`, `surfaceDim`, `surfaceBright`, `surfaceContainerLowest`, `surfaceContainerLow`, `surfaceContainer`, `surfaceContainerHigh`, `surfaceContainerHighest`, `surfaceVariant`.

### Decorative pairs (no target)

| Foreground | Background | Use | Light | Dark |
|---|---|---|---|---|
| `outlineVariant` | `surface` | dividers | 1.59 | 2.08 |
| `surfaceContainerHigh` | `surface` | skeleton block, tile fill | 1.15 | 1.29 |
| `secondaryContainer` | `surface` | banner fill, nav indicator | 1.20 | 2.00 |
| `hazardCautionContainer` | `surface` | badge fill (border is hazard colour) | 1.18 | 1.91 |
| `sheet` | `background` | sheet against screen ground | 1.05 | 1.07 |
| `tile` | `sheet` | detail tile fill | 1.10 | 1.20 |
| `sheetEdge` | `sheet` | sheet top hairline | 1.00 | 1.30 |
| `chartGrid` | `sheet` | chart baseline and ticks | 1.25 | 1.33 |
| `rangeTrack` | `sheet` | range track (scale) against sheet | 1.43 | 3.50 |

### Visual direction tokens

Not yet in Color.kt (W-009). `sheet` and `tile` equal existing surfaces, so every "all surfaces" pair applies.

| Token | Light | Dark | Note |
|---|---|---|---|
| `heroOn` | `#14181F` | `#F6F3EE` | new |
| `heroOnVariant` | `#363E4C` | `#C9CFD9` | new |
| `heroAccent` | `#A83B00` | `#FFAA73` | = `primary`, `surfaceTint` |
| `sheet` | `#FFFFFF` | `#171B23` | = `surfaceContainerLowest` (light), `surfaceContainerLow` (dark) |
| `tile` | `#F2F4F8` | `#262A34` | = `surfaceContainerLow` (light), `surfaceContainerHigh` (dark) |
| `sheetEdge` | `#FFFFFF` | `#2A303B` | = `surfaceContainerLowest` (light) |
| `chartTempLine` | `#A83B00` | `#FFAA73` | = `primary`, `surfaceTint` |
| `chartPrecipBar` | `#1F6FD6` | `#7EB8FF` | new |
| `chartGrid` | `#E3E6EC` | `#2C323D` | new |

### Atmosphere gradient stops

Bottom stop is `background`. A glow is a radial gradient from the colour to the same colour at alpha 0.

| Condition | Daypart | Stop | Light | Dark |
|---|---|---|---|---|
| clear | day | top | `#8CC8FF` | `#163E6B` |
| clear | day | mid | `#CDE6FF` | `#132E4B` |
| clear | day | glow | `#FFD99A` | `#215287` |
| clear | night | top | `#AEB6F2` | `#151B42` |
| clear | night | mid | `#DADDF8` | `#11162E` |
| clear | night | glow | `#E9E6FB` | `#2A3060` |
| partlyCloudy | day | top | `#A3C7EE` | `#24425F` |
| partlyCloudy | day | mid | `#D5E5F7` | `#172B40` |
| partlyCloudy | day | glow | `#FFE2B3` | `#2A4C6D` |
| partlyCloudy | night | top | `#B8BDE6` | `#1C2241` |
| partlyCloudy | night | mid | `#DDE0F2` | `#141A2F` |
| cloudy | day | top | `#BFCADB` | `#2E3946` |
| cloudy | day | mid | `#E1E5EB` | `#1D252F` |
| cloudy | night | top | `#C7CAD7` | `#20242F` |
| cloudy | night | mid | `#E2E4EB` | `#171B24` |
| fog | day | top | `#D6D8DB` | `#363B42` |
| fog | day | mid | `#E9EAEC` | `#23272D` |
| fog | night | top | `#D2D3DA` | `#25282E` |
| fog | night | mid | `#E6E7EB` | `#1A1D23` |
| rain | day | top | `#A1BADB` | `#1F3651` |
| rain | day | mid | `#D7DFE9` | `#152438` |
| rain | night | top | `#AAB4D9` | `#16223B` |
| rain | night | mid | `#D9DCE9` | `#11192B` |
| snow | day | top | `#CFE3F8` | `#2F4962` |
| snow | day | mid | `#EDF2F8` | `#1E3042` |
| snow | night | top | `#D3D8EB` | `#202B42` |
| snow | night | mid | `#E8EAF4` | `#171F30` |
| thunderstorm | day | top | `#B9B1D9` | `#352E52` |
| thunderstorm | day | mid | `#DCD9E8` | `#221D36` |
| thunderstorm | night | top | `#B8B0D6` | `#241B3D` |
| thunderstorm | night | mid | `#D9D5E7` | `#19142B` |
| unknown | day | top | `#E0E4EC` | `#30353F` |
| unknown | day | mid | `#ECEEF3` | `#1B2029` |
| unknown | night | top | `#E0E4EC` | `#30353F` |
| unknown | night | mid | `#ECEEF3` | `#1B2029` |

### Atmosphere foreground contrast

Lowest ratio over 25 samples per gradient segment (stops, ramps and glow blends), light / dark.

| Condition | Daypart | `heroOn` ≥ 4.5 | `heroOnVariant` ≥ 4.5 | `heroAccent` ≥ 3.0 | Result |
|---|---|---|---|---|---|
| clear | day | 10.01 / 7.23 | 6.06 / 5.11 | 3.59 / 4.29 | pass |
| clear | night | 9.12 / 11.22 | 5.52 / 7.93 | 3.27 / 6.65 | pass |
| partlyCloudy | day | 10.13 / 8.06 | 6.13 / 5.69 | 3.63 / 4.78 | pass |
| partlyCloudy | night | 9.71 / 14.00 | 5.87 / 9.90 | 3.48 / 8.30 | pass |
| cloudy | day | 10.74 / 10.60 | 6.50 / 7.49 | 3.85 / 6.28 | pass |
| cloudy | night | 10.89 / 14.00 | 6.59 / 9.89 | 3.90 / 8.30 | pass |
| fog | day | 12.45 / 10.19 | 7.53 / 7.20 | 4.46 / 6.04 | pass |
| fog | night | 11.92 / 13.34 | 7.21 / 9.43 | 4.27 / 7.91 | pass |
| rain | day | 8.94 / 11.12 | 5.41 / 7.86 | 3.20 / 6.59 | pass |
| rain | night | 8.67 / 14.30 | 5.25 / 10.11 | 3.11 / 8.48 | pass |
| snow | day | 13.55 / 8.43 | 8.20 / 5.95 | 4.86 / 4.99 | pass |
| snow | night | 12.53 / 12.77 | 7.58 / 9.02 | 4.49 / 7.57 | pass |
| thunderstorm | day | 8.77 / 11.40 | 5.30 / 8.05 | 3.14 / 6.76 | pass |
| thunderstorm | night | 8.65 / 14.60 | 5.23 / 10.32 | 3.10 / 8.65 | pass |
| unknown | day | 13.96 / 11.11 | 8.44 / 7.85 | 5.00 / 6.59 | pass |
| unknown | night | 13.96 / 11.11 | 8.44 / 7.85 | 5.00 / 6.59 | pass |

Uses: `heroOn` temperature, condition, feels-like, H/L, place, app bar icons; `heroOnVariant` local time, provenance; `heroAccent` degree glyph (decorative), focus ring.

Checked 6434 theme/foreground/background combinations; failing rows: 0.

<!-- contrast:end -->

## 4. Daily range bar [D1, D2]

| Part | Size | Colour |
|---|---|---|
| Track | 4 dp high (v2; was 8), fully rounded, min width 80 dp | `rangeTrack` |
| Day range | 8 dp high, min width 8 dp | `rangeFill` |
| Current-temperature marker (today only) | 16 dp ring around a 10 dp dot | `rangeMarkerRing` + `rangeMarkerCore` |

The ring is required: the dot directly on the fill would measure 1.48 (light) / 1.32 (dark). Position and length carry
meaning; the single fill colour is decoration, so there is no temperature gradient. Since V-004 the light track is a
quiet scale (decorative pair): every row prints its low and high as text beside the bar, so the fill (≥ 3:1 against both
track and sheet) and the marker dot (≥ 3:1 against the track) carry the graphic information. Bars sit only on `surface`,
`surfaceContainerLow` or `sheet` — never on the atmosphere.

## 5. Type (v2)

Two bundled OFL-1.1 families (licence and provenance: [VISUAL_DIRECTION.md §2](VISUAL_DIRECTION.md#2-typography)):
**Fraunces** (variable serif, axes `opsz` `wght` `SOFT` `WONK`) for numerals and headings, **Inter** (variable sans,
`opsz` `wght`) for everything else. Sizes in sp as size/line height. Data columns use Inter with tabular figures (`tnum`).
Never clamp `fontScale`, never ellipsise a value.

| Role | Face · axes | sp | Use |
|---|---|---|---|
| `heroNumeral` (= `displayLarge`) | Fraunces · wght 300, opsz 144, SOFT 100, WONK 0 · tracking −0.03 em | 112/104 compact; 136/124 medium+ | Hero temperature only [H1] |
| `headlineMedium` | Fraunces · wght 400, opsz 72, SOFT 50 | 28/34 | Detail tile values, Trip Guard next hazard |
| `headlineSmall` | Fraunces · wght 600, opsz 24, SOFT 50 | 24/30 | Place name, full-screen state titles |
| `titleLarge` | Fraunces · wght 600, opsz 20, SOFT 50 | 20/26 | Section headings, dialog titles |
| `heroCondition` | Inter · wght 500 | 20/26 | Hero condition text |
| `titleMedium` | Inter · wght 600 | 16/24 | Banner title, list primary line |
| `bodyLarge` | Inter · wght 400 | 16/24 | Hero feels-like and H/L, day rows, settings |
| `bodyMedium` | Inter · wght 400 | 14/20 | Secondary lines, banner text, summary line |
| `bodySmall` | Inter · wght 400 | 12/16 | Provenance and attribution only |
| `labelLarge` | Inter · wght 600 | 14/20 | Buttons, badges |
| `labelMedium` | Inter · wght 500, tracking +0.02 em | 12/16 | Tile labels, navigation labels |
| `chartValue` | Inter · wght 600, `tnum` | 15/20 | Temperature labels on the hourly curve |
| `chartAxis` | Inter · wght 500, `tnum` | 12/16 | Hour labels, precipitation % on the chart |

`heroNumeral`, `heroCondition`, `chartValue` and `chartAxis` are Skwirl roles (no Material slot); every other Material
role defaults to Inter 400 and is unused. `labelSmall` is not used.

## 6. Spacing, size and layout (4 dp grid)

| Token | dp | Use |
|---|---|---|
| `space1` | 4 | Icon–label gap inside a value |
| `space2` | 8 | Between controls (minimum), row internals |
| `space3` | 12 | Gutters between tiles (tile padding is `space4` 16 dp in v2) |
| `space4` | 16 | Compact screen margin, banner padding |
| `space6` | 24 | Between sections; medium/expanded margin |
| `space8` | 32 | Around full-screen empty/error content |
| `space12` | 48 | Bottom content padding above navigation |

- **Touch targets ≥ 48 × 48 dp** with ≥ 8 dp separation; visuals may be smaller. Trip Guard Stop ≥ 64 dp high.
- Rows ≥ 56 dp. Icons: 20 dp inline, 24 dp controls and weather rows, 64 dp hero condition (v2; was 48).
- Window widths: compact < 600 dp, medium 600–839, expanded ≥ 840. Single-column content max 640 dp. List pane 360 dp.
- Edge-to-edge; apply system bar, cutout and IME insets. Content scrolls behind bars, controls never sit under them.

## 7. Shape and elevation

| Shape | dp | Use |
|---|---|---|
| `extraSmall` | 4 | Skeleton blocks |
| `small` | 8 | Badges, chips |
| `medium` | 12 | Chart tooltip-free labels, small containers |
| `large` | 16 | Status banners, dialog-like panels, expanded list pane |
| `largeIncreased` | 20 | Detail tiles (v2). Material 3 Expressive slot if the pinned material3 has it, else a 20 dp `RoundedCornerShape` in `SkwirlShapes` |
| `extraLarge` | 28 | Content sheet (top corners), bottom sheets (top corners), dialogs |
| `full` | — | Buttons, range bar, hazard badges (v2), view toggle |

Elevation is tonal first: screen `surface` (level 0); tiles and the content sheet use the v2 `tile`/`sheet` roles (VISUAL_DIRECTION §3.3, light/dark mapping); app bar
scrolled and navigation bar/rail `surfaceContainer` (level 2); menus (2); dialogs `surfaceContainerHigh` (3).
No decorative shadows. On the dashboard only three things get containers (§2.4): the status banner, the content
`sheet` (one layer, not a card per section) and the detail tiles inside it. Sections inside the sheet are separated by
space and headings, never by individual cards.

## 8. Motion

| Token | ms | Easing (cubic-bezier) | Use |
|---|---|---|---|
| `motionFast` | 100 | `0.2, 0, 0, 1` | Press, toggle, icon swap |
| `motionStandard` | 200 | `0.2, 0, 0, 1` | Strip ↔ list, banner enter/exit, content crossfade, atmosphere crossfade on place/condition change, app bar hero ↔ scrolled colours |
| `motionEnter` | 300 | `0.05, 0.7, 0.1, 1` | Sheet, search, pane in |
| `motionExit` | 200 | `0.3, 0, 0.8, 0.15` | Sheet, search, pane out |
| `motionSettle` | 4000 | linear | Hero atmosphere settle (MOTION.md §1): runs once per arrival, then static |

Predictive back and sheet drag follow platform behaviour. No looping decorative motion in P0; `motionSettle` is finite (< 5 s, WCAG 2.2.2) and runs once.

**Reduced motion** applies when `Settings.Global.ANIMATOR_DURATION_SCALE` is 0 or the in-app "Reduce motion" setting is on:
all durations 0; no slides, scales, parallax, shimmer or animated mascot/weather art; scroll-to is immediate. Any progress
indicator is accompanied by text ("Refreshing…"), so a frozen indicator still reads correctly. Nothing is conveyed only by
motion, nothing flashes, and decorative animation pauses offscreen or backgrounded.

## 9. Large text (200%)

Android 14+ scales large sizes non-linearly; API 33 scales linearly, so check API 33 as the worst case.
`largeFont` = `fontScale >= 1.5` (starting value, untested).

| Element | Behaviour |
|---|---|
| Whole screen | Scrolls vertically; no fixed-height text containers |
| App bar | At `largeFont` the place name moves to the first line of content; actions stay in the bar |
| Hero | Stacks: temperature, condition (icon + text), feels-like, high, low. The numeral uses Compose text auto-size (`TextAutoSize.StepBased`) between its role size and a 44 sp floor, given in sp (Compose applies fontScale; never pre-multiply) so "−28°" never wraps or clips at 320 dp × 200 % font |
| Hourly | Defaults to list view at `largeFont`; each row may wrap to two lines. The curve strip's columns grow with their labels, the curve band keeps its height |
| Day row | Two lines ("day · icon · %", then "low · bar · high") at `largeFont` or when the bar would be < 80 dp |
| Detail tiles | One column at `largeFont` |
| Banner, buttons | Action moves below text; labels wrap |
| Navigation bar/rail | Labels stay visible; verify no clipping (W-007) |
| Sheets and dialogs | Content scrolls; primary action stays reachable |
