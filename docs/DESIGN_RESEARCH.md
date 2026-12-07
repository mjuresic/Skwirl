# Skwirl design research

Real-product patterns and the design decisions Skwirl takes from them (SPEC §2.2–2.5, §5.3). References inform patterns only:
no screenshots, assets or pixel layouts are copied into this repository. SPEC wins on conflict. Tokens and full wireframes
are task D-003.

## Mobbin

- **Source:** Mobbin MCP (claude.ai connector), 2026-12-07. **15 calls:** `mcp__claude_ai_Mobbin__search_screens` ×14,
  `mcp__claude_ai_Mobbin__search_flows` ×1. `search_sections` not called (website marketing sections). No errors, no writes.
- **Platform:** `ios` as the closest mobile analogue; `web` (desktop) only for wide layouts. Android behaviour follows
  Material 3 (top app bar, navigation bar/rail, search, bottom sheet, pickers, system back), not the iOS controls seen.
- **Evidence limits:** observations come from static preview images. No result showed a weather app's stale-cache state or
  a loading skeleton, and none was an Android or iPad screen. Decisions for those rest on SPEC and Material 3.

Reference keys (`[H1]`) are cited by the decisions further down.

### 1. Dashboard hero and details

| Ref | Observed pattern | Principle for Skwirl | Verdict and reason |
|---|---|---|---|
| H1 [Apple Weather](https://mobbin.com/screens/19c0e840-fd25-46f0-beca-25889871bc2d?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Centred place → very large temperature → condition → H/L; plain-language summary leads into hourly | One dominant number, strict reading order | **Adopt** order. **Reject** photo sky behind text: contrast varies with the image |
| H2 [Nextdoor](https://mobbin.com/screens/2731820a-1434-44b0-bc7c-e8fdd603741d?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | "As of 3:30am" directly under the place; feels-like/precipitation/wind as labelled values; source link at foot | Time of data sits next to the place; every number has a label | **Adopt** |
| H3 [(Not Boring) Weather](https://mobbin.com/screens/55b22e88-7f3f-4c78-80f3-03476719ea4c?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Giant 3D numeral; "Swipe for the 24-hour forecast" overlaps it | Personality must not hide data or require a gesture | **Reject**: gesture-only content, overlapped text (§2.5) |
| H4 [Moonlitt](https://mobbin.com/screens/0de237b7-320c-46ee-a440-b9e3ebead784?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Details sheet of grouped tiles (wind + gusts together); a tile row runs off-screen; attribution at end | Group related measures in a wrapping grid | **Adopt** grouping. **Reject** sideways tile row |
| H5 [komoot](https://mobbin.com/screens/f56b17b0-5fbd-4089-b84c-121d3cbdc3ac?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | High/low marked with up/down triangles; contextual "Tips" box | High/low need a cue besides position and colour | **Adopt** as "H"/"L" text. Tips deferred (no P0 rules) |

### 2. Hourly forecast

| Ref | Observed pattern | Principle for Skwirl | Verdict and reason |
|---|---|---|---|
| R1 [Google Maps](https://mobbin.com/screens/c683d828-1dbb-445a-b868-4487225037ba?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | "Now" first; temperature/icon/time columns; clipped next column signals scrolling | Compact columns with a visible scroll cue | **Adopt** |
| R2 [Apple Weather](https://mobbin.com/screens/82dab052-8a36-45c7-a790-4ee414f5d100?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Full-day temperature curve with H/L markers; precipitation chart below; actual/feels-like switch | A chart shows shape but needs a text equivalent | **Reject for P0**: second visualisation, hard to read non-visually |
| R3 [(Not Boring) Weather](https://mobbin.com/screens/b8a9fbc9-3b39-4ad1-bd7e-cec61cc735c4?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Value table driven by a drag scrubber over a curve | Values must not depend on precise dragging | **Reject** scrubber (§2.5 motor). The label/value table informs the list view |

### 3. Daily forecast with range bars

| Ref | Observed pattern | Principle for Skwirl | Verdict and reason |
|---|---|---|---|
| D1 [Apple Weather](https://mobbin.com/screens/c56345fa-fc98-445f-9a38-3c8b44297e28?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Row: day, icon, low, bar on a shared scale, high; dot on today's bar for "now" | Bars compare days; numbers carry the exact values | **Adopt**. **Reject** dimmed low value and thin low-contrast track |
| D2 [Nextdoor](https://mobbin.com/screens/2731820a-1434-44b0-bc7c-e8fdd603741d?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Droplet icon + percentage on every row | Precipitation probability is always visible | **Adopt** |
| D3 [Tide Guide](https://mobbin.com/screens/f71e9db3-891d-43c4-93e4-10b1b9439f8e?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | A tall card per day with curve, sun/moon times, tide values | Density per day buries comparison | **Reject**: wall of identical cards (§2.4) |
| D4 [(Not Boring) Weather](https://mobbin.com/screens/7d1c22c0-bd02-48ad-bc17-68d92ac4bc03?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Eight day columns, high over grey low, in a widget | Columns fit glanceable surfaces only | **Reject** for app: cannot hold at 200% font |

### 4. City search and saved places

| Ref | Observed pattern | Principle for Skwirl | Verdict and reason |
|---|---|---|---|
| S1 [Apple Weather: search flow](https://mobbin.com/flows/37dda8db-f651-41b1-a6e8-c79091d63263?tab=screens&utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Same name listed with region/country; tap opens a forecast preview | Disambiguate, then let the user check before saving | **Adopt** |
| S2 [Apple Weather: add city](https://mobbin.com/flows/0fdd8f2c-e711-41fa-bf58-3491a94e591e?tab=screens&utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Preview with explicit Cancel/Add; long result names truncated on one line | Saving is explicit and reversible | **Adopt** save action. **Reject** truncation |
| S3 [inDrive](https://mobbin.com/screens/3a6d0836-55d6-46d4-abab-63666d1b3a96?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Labelled field; two-line results: name, then region and country | Two lines wrap cleanly | **Adopt** |
| S4 [corner](https://mobbin.com/screens/3e34e9e8-ee0f-4ab8-8870-24e22829469a?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Headed sections before typing: nearby, popular, all | Useful content before the first keystroke | **Adopt** headings for Saved/Recent. **Reject** popular/all lists |
| S5 [Apple Weather: places](https://mobbin.com/screens/046b2b04-5266-40d4-b93e-b222facb1734?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Saved cards: name, local time, temperature, condition, H/L; search on same screen | A saved place is a mini forecast with its local time | **Adopt** content. **Reject** photo cards |

### 5. Map with bottom sheet, journey timeline, departure time

| Ref | Observed pattern | Principle for Skwirl | Verdict and reason |
|---|---|---|---|
| J1 [Apple Maps](https://mobbin.com/screens/233453f6-9d0f-437a-9638-53f2ecb17154?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Route above; sheet with summary, profile and one primary action | Map for context, sheet for facts | **Adopt** |
| J2 [Rivian](https://mobbin.com/screens/475b81eb-7800-42d9-9624-da47c3d947fd?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Sheet: distance, duration, arrival, stop count and a caveat strip; icon pills on route | Summary states the main caveat | **Adopt** summary + caveat. **Reject** crowded pills |
| J3 [Mercedes-Benz](https://mobbin.com/screens/65bad17a-da8f-4acd-97e2-99259b76f7c4?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Duration/distance headline; origin/destination rows with drag handles | Editable endpoint list in the sheet | **Adopt** list; reorder by move up/down buttons, **no drag-only** |
| T1 [Apple Maps: stops](https://mobbin.com/screens/25c43d7c-5508-41b9-9757-083ad450e40f?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Vertical rail, stop + time, passed stops collapsed, "Delays" in words beside red | Linear timeline; state written, not only coloured | **Adopt** |
| T2 [Trainline](https://mobbin.com/screens/d4ecbdab-8650-4a2a-97b0-679340c754f0?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Time column left, place right, interruption as its own block, refresh button | Stops and hazard zones are distinct rows | **Adopt** |
| T3 [Google Maps](https://mobbin.com/screens/3c734867-91b0-40c5-ac9a-9e28492c2b3b?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Now/Leave/Arrive tabs with wheel picker | "Now" is one tap | **Adopt** "Now"; Material time picker, not wheels |
| T4 [Uber](https://mobbin.com/screens/03943ca7-f87f-404e-9069-c15df7934061?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Picker shows resulting dropoff time, time zone and "times are estimate" note | Show the consequence and uncertainty while choosing | **Adopt** |

### 6. Alerts and warnings

| Ref | Observed pattern | Principle for Skwirl | Verdict and reason |
|---|---|---|---|
| A1 [(Not Boring) Weather](https://mobbin.com/screens/8e62632f-0569-4f20-9ed1-dc340e164f8c?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Pill under the place: warning icon + severity + hazard + "+2" | Warning sits above weather, in words | **Adopt** placement for later; full-width, wrapping |
| A2 [(Not Boring) Weather](https://mobbin.com/screens/5c5e4b4f-7a37-4650-9e55-01d6761d6b45?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Count heading and one row per alert, on an external web page with terms | List every reason; keep provenance | **Adopt** list, in-app |
| A3 [Realtor.com](https://mobbin.com/screens/bd3fcf98-9ae3-4bca-921f-c9dc9c82c5d7?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Icon + category + severity word + one-line reason + provider | Severity = icon + word + reason | **Adopt** for LOW/CAUTION/HIGH/UNKNOWN |

### 7. Empty, error, offline and freshness states

| Ref | Observed pattern | Principle for Skwirl | Verdict and reason |
|---|---|---|---|
| E1 [Dimensional](https://mobbin.com/screens/70057d66-c089-432f-960a-169a0038b45c?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Inline failure banner with Retry over existing layout | A failed refresh does not replace content | **Adopt**. **Reject** covering content |
| E2 [Qantas](https://mobbin.com/screens/18f77caf-19d5-4199-98b4-a36f34096d23?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Full-screen offline title + "Try again", plus a toast repeating it | One clear message with one action | **Adopt** message. **Reject** duplicate toast |
| E3 [Whering](https://mobbin.com/screens/a51e3129-3023-4ec3-92ee-0e7643a7bd08?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Header and navigation stay; only content area shows error + Retry | Keep navigation usable in errors | **Adopt** |
| E4 [Lloyds](https://mobbin.com/screens/8d0513bd-a25f-4140-a302-6e66d19e62c2?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | "Data last updated on <date> at <time>" beside the data | Absolute timestamp, not only "recently" | **Adopt** |
| E5 [Tock](https://mobbin.com/screens/4c93831b-d77d-4f2c-bbbe-da5f258bc295?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Empty list: title, one line, button | Empty state offers the next action | **Adopt** |
| E6 [CAVA](https://mobbin.com/screens/ce5aec66-cd38-4832-8a41-114f59ed10e2?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Empty text says "tap '+' above" | Do not point at controls by position | **Reject**: useless to screen reader users |

### 8. Wide and adaptive layouts (desktop web analogue)

| Ref | Observed pattern | Principle for Skwirl | Verdict and reason |
|---|---|---|---|
| W1 [komoot](https://mobbin.com/screens/e9de863d-ca83-4ccf-9dec-861e7415f711?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Detail/weather column beside a large map | Two panes with distinct jobs | **Adopt** for expanded width |
| W2 [Tripadvisor](https://mobbin.com/screens/461dcb52-74b2-46ad-bc03-97d2673b8665?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Timeline list left, matching pins on map right | List is primary; map mirrors it | **Adopt** for journey |
| W3 [7shifts](https://mobbin.com/screens/7942bea6-0a5e-441f-aeae-015af9956777?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Persistent sidebar, summary row, card grid | Rail plus panes, not stretched phone UI | **Adopt** rail only. **Reject** card grid |

### 9. Units and settings

| Ref | Observed pattern | Principle for Skwirl | Verdict and reason |
|---|---|---|---|
| U1 [Apple Weather](https://mobbin.com/screens/702623ec-8704-4d6d-a79c-0a3c4b6562a7?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Per-measure units, system default, restore defaults | Respect system default when units arrive | **Defer**: unit selection is out of W-018 |
| U2 [Booking.com](https://mobbin.com/screens/490790cc-85e2-4fc7-8087-3baa9f9e2abe?utm_source=claude&utm_medium=ai-assistant&utm_source_platform=mcp) | Short grouped list ending in About/privacy | One flat settings screen | **Adopt** |

## Weather screen design decisions (W-006, W-009, W-014)

Compact layout: one vertical scroll; sections separated by spacing and headings. Only the status banner and detail tiles
get containers (§2.4). Solid theme surfaces behind all text; weather icons are vectors with text equivalents.

```text
[Place name ▾]                     [Save] [Refresh] [More]
[status banner — only when stale / offline / refresh failed]
Local time 14:20 · Mon 7 Dec
 18°C   (icon)  Partly cloudy
Feels like 16°C        H 21°C · L 12°C
Forecast for 14:15 · Retrieved 14:17 · Open-Meteo
## Next 24 hours                              [View as list]
Rain most likely 17:00 (60%).
| Now | 15:00 | 16:00 | 17:00 | 18:00 | …
| ico |  ico  |  ico  |  ico  |  ico  |
| 18° |  18°  |  17°  |  15°  |  14°  |
| 10% |  20%  |  40%  |  60%  |  50%  |
## 7 days
Today (ico) 10%   12° ▕──███●███──▏ 21°
Sun   (ico) 60%   11° ▕─████─────▏ 17°
## Details
[Humidity] [Wind / gusts] [Visibility] [Sunrise / sunset]
Weather data by Open-Meteo.com (link)
[ Weather ]                    [ Journey ]
```

**Hero** [H1, H2, H5]
- Order: place → local time → temperature + condition → feels-like and H/L → provenance line. Local time is the place's zone.
- Temperature is the only display-size text. Place selector opens saved places/search. Mascot, if present, is small,
  decorative, and never behind data.
- Values are model output: say "Forecast for <valid time>", never "observed" or "measured".

**Hourly strip** [R1; rejects R2, R3]
- 24 hourly entries from the current hour in the place's zone; first labelled "Now"; mark the date change with "Tomorrow".
- Every column: time, icon, temperature, precipitation probability with a "Precip." row label or droplet icon. Show 0%;
  show "—" when missing, never zero (§5.1).
- Summary line is a deterministic template from the same data; omit it if inputs are missing.
- "View as list" gives rows with time, condition, temperature and probability. It is the default at large font scale (≥1.5,
  a starting value to verify). Horizontal scroll is never the only route to the data.
- Sunrise/sunset stay in Details rather than as extra columns, so the strip is exactly 24 forecasts.

**Daily list** [D1, D2; rejects D3, D4]
- Seven local dates, one row each: day, icon, precipitation probability, low, bar, high.
- All bars share one scale (week minimum to week maximum). Today's dot marks the current temperature. Numbers use full-contrast
  text; bar and dot need ≥3:1 against surface and track. Length and position carry meaning; colour is decoration.
- Missing low or high: no bar, "—" in its place.

**Details grid** [H4]
- Humidity, wind with gusts, visibility, sunrise/sunset: two columns, one at large font. Each tile is label + value + unit.
- Visibility is an hourly field, so its tile names the hour. Absent values read "Not available". Units: °C, km/h, mm; format
  visibility from metres.

**Source and timestamps** [H2, E4]
- Hero line: valid time, retrieval time, provider. Add the date when retrieval was not today.
- Footer: linked attribution. Settings → Data sources repeats it.
- Retrieval time and forecast valid time are always labelled separately (§5.3).

**States** (SPEC §5.3, W-014; no Mobbin reference for loading or weather-specific staleness)

| State | Behaviour |
|---|---|
| No place yet | Short welcome; "Search for a place" primary, "Use my location" secondary. No permission prompt before a tap [E5] |
| First load, no cache | Place name plus static skeleton of hero/rows; one "Loading forecast" announcement; no shimmer with animations off |
| Refresh with data | Content stays; small progress indicator; Refresh disabled while running; scroll and focus unchanged |
| Stale | Banner: clock icon, "Out of date · retrieved 2 h ago (12:10)", Refresh. Defaults: 15 min current, 60 min forecast |
| Offline with cache | Same banner with offline icon and "Offline" text; saved places with cache stay usable [E1] |
| Refresh failed | "Couldn't refresh. Showing forecast from 12:10." + Retry; inline, not a toast [E1, E2] |
| No cache + offline/error | Content area: cause in plain words, Retry, "Choose another place"; app bar and navigation stay [E2, E3] |
| Partial data | Render what exists; "—" with spoken "not available" per missing value |
| Beyond coverage | Drop past hours/days; if nothing covers now, replace hero values with "No forecast for the current time" + Retry |

- Pull-to-refresh is a shortcut only; the visible Refresh button does the same.
- No P0 alert content. A later advisory uses the banner slot below the app bar [A1, A3], labelled "forecast-based", never as
  an official warning.

**Accessibility** (§2.5)
- *TalkBack order:* app bar → banner → hero → hourly heading, summary, list toggle, hours → 7-day heading, rows → details
  heading, tiles → attribution → bottom navigation. Section titles use heading semantics.
- *Grouping:* hero is one node, e.g. "Split. Forecast: 18 degrees Celsius, partly cloudy, feels like 16. High 21, low 12."
  Provenance is a second node. Each hour, day row and tile is one node ("Sunday: low 11, high 17 degrees, rain, 60 percent
  chance of precipitation"). Range bars and weather artwork have no separate semantics.
- *Non-colour cues:* icon + word for conditions and states, "H"/"L" labels, "Offline"/"Out of date" in text.
- *Announcements:* polite, once, for load complete, refresh result and new errors; nothing on timer-driven age changes.
- *200% font:* never clamp or ellipsise values. Hero stacks vertically; day rows break into "day · icon · %" then
  "low · bar · high"; hourly switches to list; tiles go single column; app-bar place name wraps or moves below the actions.
- *Input:* all controls ≥48dp with ≥8dp separation; D-pad/keyboard order matches reading order; no swipe-only features.

**Expanded width** [W1, W3]: navigation rail; saved places as a list pane; forecast pane with hero + hourly above, daily and
details side by side only when each keeps a readable width. Same order for TalkBack.

## Screen inventory (wireframe level)

Two top-level destinations: **Weather** and **Journey** (§2.4). Small tasks use sheets or dialogs.

| Screen | Layout decisions | States | Trace |
|---|---|---|---|
| Weather home | As above | See states table | H1, H2, R1, D1 |
| Search (full screen) | Back + focused field with clear and IME Search; before typing: "Use my location", Saved, Recent; results: name, then region · country; ~300 ms debounce; select opens forecast with Save | Loading, results (count announced once), no match, offline, error + Retry | S1–S4 |
| Saved places (sheet; list pane when wide) | Plain rows: name, region, local time, temperature, condition, H/L, age if stale; row menu: move up/down, remove with Undo | Empty with "Search for a place"; per-row missing/stale data | S5, E5, E6 |
| Settings / About | From app bar: telemetry toggle (off by default), clear searches, clear cache, data sources, privacy, version, licences | Confirm destructive clears | U2; U1 deferred |
| Journey input (P1) | Origin, ordered waypoints with stop duration, destination, departure; move buttons; demo preset | Validation errors inline; routing unavailable | J3, T3 |
| Journey map (P1) | Map + bottom sheet: distance, drive and stop time, arrival, coverage, data age, caveat; drag handle has expand/collapse actions; camera holds on departure change | Loading route; no token/map → timeline only | J1, J2 |
| Journey timeline (P1) | Time column + rail; checkpoint row: ETA (estimate), distance, weather, severity icon + word + reasons; stops show arrive/leave; hazard zones headed rows | UNKNOWN and partial coverage explicit, never shown as LOW | T1, T2, A3 |
| Departure control (P1) | Slider 0–24 h, 30-min steps, with "Earlier"/"Later" buttons, "Now", time picker and recommended departure; shows departure and arrival date/time + risk summary; announce on release only | No recommendation feasible; forecast horizon exceeded | T3, T4, §6.3 |
| Trip Guard active (P1) | A state of Journey: next hazard in large text, ETA, Stop; no attention-demanding controls. Not covered by this research | Defined in D-003 | §2.5, §7 |

Wide journey layout: timeline pane beside the map, timeline first in traversal [W2].

## RainViewer

- **Source:** public pages on rainviewer.com, read with a web fetch tool, accessed 2026-12-07 (SPEC §2.1, §2.4).
- **Evidence limits:** the tool returns model-summarised page text, not images. The app was not installed or seen, so
  observations rest on RainViewer's own descriptions. No screenshots or assets were saved.

Source keys, all under `https://www.rainviewer.com`: [home](https://www.rainviewer.com/),
[features](https://www.rainviewer.com/features.html), [9.0](https://www.rainviewer.com/blog/9-0-for-android.html) (2026-12-02),
[8.0](https://www.rainviewer.com/blog/radar-wins-the-map-screen.html) (2026-09-09),
[player](https://www.rainviewer.com/blog/all-new-radar-animation-player.html) (2023-02-15),
[NWS](https://www.rainviewer.com/blog/rainviewer-adds-national-weather-service-alerts.html) (2022-09-06),
[colours](https://www.rainviewer.com/api/color-schemes.html),
[maps API](https://www.rainviewer.com/api/weather-maps-api.html).

| Ref · source · accessed | Observation | Skwirl verdict and reason |
|---|---|---|
| V1 forecast hierarchy · 9.0 · 2026-12-07 | Forecast tab order: 2 h nowcast, intensity chart, radar preview, hourly and daily, condition cards; two columns on wide screens | **Adopt** a short precipitation answer high up and two-column reflow. **Reject** the order: P0 has no nowcast data, so hero stays first |
| V2 totals · 9.0 · 2026-12-07 | Last-24 h and next-24 h rainfall shown as a pair beside current temperature and H/L | **Reject** a past/future pair: Skwirl has no observed data in P0. A next-24 h total, labelled as forecast, is a possible later addition |
| V3 dry periods · 9.0 · 2026-12-07 | Hourly and daily rain amounts appear only where rain occurs | **Reject** blank-as-dry: Skwirl keeps 0 distinct from missing "—" (§5.1) |
| V4 time and status · 8.0 · 2026-12-07 | Map player shows one time value instead of several readings; a LIVE badge marks current data | **Adopt** one prominent time per view. **Reject** "LIVE": cached model output needs valid time and age |
| V5 timeline gaps · 8.0 · 2026-12-07 | Frame markers; on iOS their density adapts to the range so real coverage gaps stay visible | **Adopt**: show missing hours or frames as gaps; never interpolate them away |
| V6 playback · player, 8.0, features · 2026-12-07 | Ranges have included 1 h back to 2 h ahead, 6 h and a 48 h archive; interval and speed sit behind one arrow button | P3: **adopt** a short window with Play/Pause and previous/next buttons, static by default with reduced motion. **Reject** long archives |
| V7 nowcast vs forecast · home, features · 2026-12-07 | Radar-based 2 h nowcast (own product, updated every 10 min) is listed apart from the model forecast | **Adopt** three words, never mixed: *Observed* (radar), *Nowcast* (extrapolation), *Forecast* (model) |
| V8 layer control · 8.0 · 2026-12-07 | Layer button shows the active layer's name as text, not an icon | **Adopt**: visible, speakable state |
| V9 map controls · 8.0 · 2026-12-07 | Favourites and share removed from the map; an eye button gives fullscreen map with minimised player | **Adopt** few map controls. **Reject** the unlabelled eye mode for P3 |
| V10 point inspection · 8.0, features · 2026-12-07 | Tap the map for precipitation at that point (listed as a paid feature) | **Reject** as the only route: needs a text equivalent for the selected place (§2.5) |
| V11 location selection · 8.0, features · 2026-12-07 | Android map search opened only saved places (full search "planned"), iOS searched anywhere; free tier saves 2 places | **Reject** both limits: Skwirl searches any place and saving is not tier-capped |
| V12 legend · colours · 2026-12-07 | One scheme (Universal Blue); legend table is dBZ with separate rain and snow colours, no intensity words in the fetched text | **Reject** a bare dBZ/colour key: use "Light/Moderate/Heavy", rain or snow in words, thresholds stated |
| V13 alerts · home, NWS · 2026-12-07 | Alerts by place, precipitation type and intensity; official warnings are separate, and NWS ones (2022 post, US) show event and expiry times | **Adopt** source plus validity window. **Reject** letting forecast-derived advice look official; no push alerts in P0 |
| V14 coverage · maps API · 2026-12-07 | A coverage mask marks where no radar exists | P3: **adopt**; "no coverage" must not read as "no rain" |

### Radar API feasibility (P3 only)

Pages: [API](https://www.rainviewer.com/api.html), [transition FAQ](https://www.rainviewer.com/api/transition-faq.html),
[maps API](https://www.rainviewer.com/api/weather-maps-api.html), [terms](https://www.rainviewer.com/terms.html)
(effective 2025-06-02), [feed](https://api.rainviewer.com/public/weather-maps.json).

| Topic | What the pages say | Status |
|---|---|---|
| Quota / rate limit | **Conflict:** transition FAQ sets 100 requests per IP per minute (from 2026-01-01); API page FAQ says no hard limits are posted, abuse may be blocked | Both statements verified on 2026-12-07; enforced limit could not verify |
| Attribution | **Conflict in strength:** terms of use on the API page "kindly ask" for a source mention with link; its FAQ says you "must" credit with a link. Treat as required | Verified on 2026-12-07 |
| Caching | "Cache aggressively" / caching recommended. No permitted retention period or offline redistribution rule found; site terms restrict copying content | Recommendation verified on 2026-12-07; permitted duration could not verify |
| Commercial use | Free for personal, educational and small community projects; commercial or high-volume use needs agreed terms | Verified on 2026-12-07 |
| Availability | No SLA, no availability guarantee, access may be withdrawn. Feed answered with 13 past frames at 10 min steps; `nowcast` and satellite arrays empty. No key needed | Verified on 2026-12-07 (one request; tiles not requested; status page content could not verify) |
| Limits of data | Past 2 h only, max zoom 7, 256/512 px tiles, Universal Blue only; nowcast discontinued 2026-01-01 although the API page FAQ still mentions nowcast frames | Verified on 2026-12-07 |
| Coverage by country | Not checked (sources page and coverage tiles not fetched) | Could not verify |

Recommendation: feasible only as an optional, removable P3 overlay of *observed* radar for an interview/educational build,
with visible attribution, client caching and graceful failure. Do not plan a nowcast on it. At zoom 7 it suits regional
context, not street level. Re-verify terms, limits and coverage of the demo area before implementation.

### Takeaways for the dashboard

1. Keep "Forecast for <time>" for all P0 values; reserve "Observed", "Nowcast" and "Live" until a source supports them.
2. One valid time near the hero, retrieval time and age separate and labelled (V4); matches the decisions above.
3. Put the plain-language precipitation line high in the hourly section, with units and a time window (V1).
4. Zero, missing and outside coverage are three different states, in text (V3, V5, V14).
5. Any intensity or severity scale uses words first, colour second, with its source named (V12, V13).
