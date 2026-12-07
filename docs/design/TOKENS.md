# Skwirl design tokens (D-003)

Implementation input for W-006. Screens that use them: [SCREENS.md](SCREENS.md). Sources: SPEC §2.4/§2.5,
[DESIGN_RESEARCH.md](../DESIGN_RESEARCH.md) (reference IDs in brackets), [ACCESSIBILITY.md](../ACCESSIBILITY.md).
Ratios below are computed; nothing here has been verified on a device or by a screen reader.

## 1. Colour rules

- **Warm acorn accent** (`primary`, `rangeFill`) on **ink/slate neutrals** (§2.4). Light is the reference theme; dark is
  equal in scope. Follow the system theme.
- **Dynamic colour: off.** Wallpaper colours would void the measured pairs and blur hazard meaning.
- Solid surfaces behind all text. No photo skies, gradients or blur behind data [H1 reject].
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

Run from the repository root with `python3 docs/design/contrast.py` (Python 3.15.2, 2026-12-07, exit 0). The block between
the markers is its unedited output. [contrast.py](contrast.py) owns the hex values: change them there, rerun, paste.

<!-- contrast:begin -->

### Token values

| Token | Light | Dark |
|---|---|---|
| `primary` | `#8A4B0F` | `#FFB779` |
| `onPrimary` | `#FFFFFF` | `#4C2700` |
| `primaryContainer` | `#FFDCC0` | `#6B3A07` |
| `onPrimaryContainer` | `#301400` | `#FFDCC0` |
| `secondary` | `#4A5A70` | `#B7C7E0` |
| `onSecondary` | `#FFFFFF` | `#213145` |
| `secondaryContainer` | `#D6E2F5` | `#37475D` |
| `onSecondaryContainer` | `#0F1C2E` | `#D6E2F5` |
| `tertiary` | `#1F5F8B` | `#96CCF8` |
| `onTertiary` | `#FFFFFF` | `#003352` |
| `tertiaryContainer` | `#CDE5FF` | `#004A74` |
| `onTertiaryContainer` | `#001D32` | `#CDE5FF` |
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
| `inversePrimary` | `#FFB779` | `#8A4B0F` |
| `surfaceTint` | `#8A4B0F` | `#FFB779` |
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
| `rangeTrack` | `#7F8795` | `#69717F` |
| `rangeFill` | `#5A2E00` | `#FFD9B8` |
| `rangeMarkerCore` | `#171C26` | `#FFFFFF` |
| `rangeMarkerRing` | `#F8F9FC` | `#0F131A` |

### Required pairs

For multi-background rows the ratio is the lowest across the set; its background is named.

| Foreground | Background | Use | Min | Light | Dark | Result |
|---|---|---|---|---|---|---|
| `onPrimary` | `primary` | text/icon on filled primary | 4.5 | 6.78 | 7.70 | pass |
| `onPrimaryContainer` | `primaryContainer` | text/icon on primary container | 4.5 | 13.25 | 7.27 | pass |
| `onSecondary` | `secondary` | text/icon on filled secondary | 4.5 | 7.02 | 7.71 | pass |
| `onSecondaryContainer` | `secondaryContainer` | text/icon on secondary container | 4.5 | 13.09 | 7.22 | pass |
| `onTertiary` | `tertiary` | text/icon on filled tertiary | 4.5 | 6.84 | 7.70 | pass |
| `onTertiaryContainer` | `tertiaryContainer` | text/icon on tertiary container | 4.5 | 13.29 | 7.28 | pass |
| `onError` | `error` | text/icon on filled error | 4.5 | 7.61 | 7.71 | pass |
| `onErrorContainer` | `errorContainer` | text/icon on error container | 4.5 | 12.77 | 7.23 | pass |
| `onBackground` | `background` | body text | 4.5 | 16.21 | 14.75 | pass |
| `onSurface` | all surfaces | body text, values | 4.5 | 12.31 (surfaceDim) | 8.11 (surfaceVariant) | pass |
| `onSurfaceVariant` | all surfaces | secondary text, icons | 4.5 | 6.43 (surfaceDim) | 6.09 (surfaceVariant) | pass |
| `primary` | all surfaces | text button, link, focus ring, control | 4.5 | 4.89 (surfaceDim) | 5.99 (surfaceVariant) | pass |
| `secondary` | all surfaces | secondary emphasis text | 4.5 | 5.07 (surfaceDim) | 5.97 (surfaceVariant) | pass |
| `tertiary` | all surfaces | precipitation icon and % | 4.5 | 4.93 (surfaceDim) | 5.98 (surfaceVariant) | pass |
| `error` | all surfaces | inline error text | 4.5 | 5.49 (surfaceDim) | 6.02 (surfaceVariant) | pass |
| `outline` | all surfaces | field and control borders | 3.0 | 3.75 (surfaceDim) | 3.57 (surfaceVariant) | pass |
| `inverseOnSurface` | `inverseSurface` | snackbar text | 4.5 | 11.54 | 10.34 | pass |
| `inversePrimary` | `inverseSurface` | snackbar action | 4.5 | 7.64 | 5.38 | pass |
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
| `rangeFill` | `rangeTrack` | bar against track | 3.0 | 3.17 | 3.71 | pass |
| `rangeFill` | `surface` / `surfaceContainerLow` | bar against screen | 3.0 | 10.44 (surfaceContainerLow) | 13.03 (surfaceContainerLow) | pass |
| `rangeTrack` | `surface` / `surfaceContainerLow` | track against screen | 3.0 | 3.28 (surfaceContainerLow) | 3.50 (surfaceContainerLow) | pass |
| `rangeMarkerCore` | `rangeMarkerRing` | marker dot inside ring | 3.0 | 16.21 | 18.61 | pass |
| `rangeMarkerRing` | `rangeFill` | marker ring against bar | 3.0 | 10.92 | 14.06 | pass |
| `rangeMarkerRing` | `rangeTrack` | marker ring against track | 3.0 | 3.43 | 3.78 | pass |
| `rangeMarkerCore` | `surface` / `surfaceContainerLow` | marker dot against screen | 3.0 | 15.49 (surfaceContainerLow) | 17.24 (surfaceContainerLow) | pass |

"All surfaces" = `background`, `surface`, `surfaceDim`, `surfaceBright`, `surfaceContainerLowest`, `surfaceContainerLow`, `surfaceContainer`, `surfaceContainerHigh`, `surfaceContainerHighest`, `surfaceVariant`.

### Decorative pairs (no target)

| Foreground | Background | Use | Light | Dark |
|---|---|---|---|---|
| `outlineVariant` | `surface` | dividers | 1.59 | 2.08 |
| `surfaceContainerHigh` | `surface` | skeleton block, tile fill | 1.15 | 1.29 |
| `secondaryContainer` | `surface` | banner fill, nav indicator | 1.24 | 1.96 |
| `hazardCautionContainer` | `surface` | badge fill (border is hazard colour) | 1.18 | 1.91 |

Checked 278 theme/foreground/background combinations; failing rows: 0.

<!-- contrast:end -->

## 4. Daily range bar [D1, D2]

| Part | Size | Colour |
|---|---|---|
| Track | 8 dp high, fully rounded, min width 80 dp | `rangeTrack` |
| Day range | 8 dp high, min width 8 dp | `rangeFill` |
| Current-temperature marker (today only) | 16 dp ring around a 10 dp dot | `rangeMarkerRing` + `rangeMarkerCore` |

The ring is required: the dot directly on the fill would measure 1.48 (light) / 1.32 (dark). Position and length carry
meaning; the single fill colour is decoration, so there is no temperature gradient. Bars sit only on `surface` or
`surfaceContainerLow`.

## 5. Type

System default family (no bundled font). Material 3 roles; sizes in sp as size/line height. Numeric columns use tabular
figures (`tnum`). Never clamp `fontScale`, never ellipsise a value.

| Role | sp | Use |
|---|---|---|
| `displayLarge` | 57/64 | Hero temperature only [H1] |
| `headlineMedium` | 28/36 | Trip Guard next hazard |
| `headlineSmall` | 24/32 | Hero condition; full-screen state titles |
| `titleLarge` | 22/28 | App bar place name, screen titles |
| `titleMedium` | 16/24, 500 | Section headings, detail values, list primary line |
| `bodyLarge` | 16/24 | Hero feels-like and H/L, day rows, settings |
| `bodyMedium` | 14/20 | Secondary lines, banner text, hourly values |
| `bodySmall` | 12/16 | Provenance and attribution only |
| `labelLarge` | 14/20, 500 | Buttons, badges |
| `labelMedium` | 12/16, 500 | Tile and hour labels, navigation labels |

Other M3 roles keep their defaults and are unused. `labelSmall` is not used.

## 6. Spacing, size and layout (4 dp grid)

| Token | dp | Use |
|---|---|---|
| `space1` | 4 | Icon–label gap inside a value |
| `space2` | 8 | Between controls (minimum), row internals |
| `space3` | 12 | Tile padding and gutters |
| `space4` | 16 | Compact screen margin, banner padding |
| `space6` | 24 | Between sections; medium/expanded margin |
| `space8` | 32 | Around full-screen empty/error content |
| `space12` | 48 | Bottom content padding above navigation |

- **Touch targets ≥ 48 × 48 dp** with ≥ 8 dp separation; visuals may be smaller. Trip Guard Stop ≥ 64 dp high.
- Rows ≥ 56 dp. Icons: 20 dp inline, 24 dp controls and weather rows, 48 dp hero condition.
- Window widths: compact < 600 dp, medium 600–839, expanded ≥ 840. Single-column content max 640 dp. List pane 360 dp.
- Edge-to-edge; apply system bar, cutout and IME insets. Content scrolls behind bars, controls never sit under them.

## 7. Shape and elevation

| Shape | dp | Use |
|---|---|---|
| `extraSmall` | 4 | Skeleton blocks |
| `small` | 8 | Badges, chips |
| `medium` | 12 | Detail tiles, banners |
| `large` | 16 | Dialog-like panels, expanded list pane |
| `extraLarge` | 28 | Bottom sheets (top corners), dialogs |
| `full` | — | Buttons, range bar |

Elevation is tonal first: screen `surface` (level 0); tiles `surfaceContainerLow` (0); app bar scrolled and navigation
bar/rail `surfaceContainer` (level 2); sheets `surfaceContainerLow` (1); menus (2); dialogs `surfaceContainerHigh` (3).
No decorative shadows. Only the status banner and detail tiles get containers on the dashboard (§2.4).

## 8. Motion

| Token | ms | Easing (cubic-bezier) | Use |
|---|---|---|---|
| `motionFast` | 100 | `0.2, 0, 0, 1` | Press, toggle, icon swap |
| `motionStandard` | 200 | `0.2, 0, 0, 1` | Strip ↔ list, banner enter/exit, content crossfade |
| `motionEnter` | 300 | `0.05, 0.7, 0.1, 1` | Sheet, search, pane in |
| `motionExit` | 200 | `0.3, 0, 0.8, 0.15` | Sheet, search, pane out |

Predictive back and sheet drag follow platform behaviour. No looping decorative motion in P0.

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
| Hero | Stacks: icon, temperature, condition, feels-like, high, low. Unit may wrap after the number |
| Hourly | Defaults to list view at `largeFont`; each row may wrap to two lines |
| Day row | Two lines ("day · icon · %", then "low · bar · high") at `largeFont` or when the bar would be < 80 dp |
| Detail tiles | One column at `largeFont` |
| Banner, buttons | Action moves below text; labels wrap |
| Navigation bar/rail | Labels stay visible; verify no clipping (W-007) |
| Sheets and dialogs | Content scrolls; primary action stays reachable |
