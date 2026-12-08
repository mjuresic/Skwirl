# Skwirl screens (D-003)

Wireframe-level decisions for UI tasks. Tokens: [TOKENS.md](TOKENS.md). Bracketed IDs are references in
[DESIGN_RESEARCH.md](../DESIGN_RESEARCH.md); accessibility rules come from SPEC §2.5 and
[ACCESSIBILITY.md](../ACCESSIBILITY.md). Quoted text is English source copy (externalise as resources). Wireframe values
are invented examples. Nothing here has been tested on a device.

## 0. Inventory and navigation

| # | Screen | Presentation | Tier | Tasks | Trace |
|---|---|---|---|---|---|
| 1 | Weather home | Top-level destination | P0 | W-009, W-014 | H1, H2, H4, H5, R1, D1, D2, E1–E4, V1, V3–V5, V7 |
| 2 | Search and results | Full screen; list pane when expanded | P0 | W-011, W-013 | S1–S4, E5, V11 |
| 3 | Saved places | Bottom sheet; list pane when expanded | P0 | W-012 | S5, E5, E6, V11 |
| 4 | Settings, about, data sources | Full screen | P0 | W-018 | U2, E4 |
| 5 | Journey route input | Journey destination, no route yet | P1 | J-008 | J3, T3 |
| 6 | Journey map and timeline | Journey destination, route planned | P1 | J-009, J-010 | J1, J2, T1, T2, A3, W1, W2, V8, V9 |
| 7 | Departure sheet | Bottom sheet; inline when expanded | P1 | J-012, J-013 | T3, T4, R3 (reject) |
| 8 | Trip Guard active | State of Journey, not a destination | P1 | G-006 | SPEC §7; T1, A3 (no Mobbin research) |

```text
Weather ──┬─ place selector ─> Saved places ──> Search
          ├─ More ─> Saved places | Settings
Journey ──┴─ Route input ─> Map + timeline ─> Departure sheet ─> (Start) Trip Guard
```

- Two top-level destinations: **Weather** (start) and **Journey** [§2.4]. Journey is a flagged placeholder until P1 (W-007).
- Compact width: bottom navigation bar. Medium and expanded: navigation rail. Expanded (≥ 840 dp): list-detail (Weather)
  or timeline + map (Journey) [W1–W3].
- Sheets and dialogs for small tasks: saved places, departure, time picker, confirmations. No extra destinations.
- Back: closes menu/dialog/sheet, then search or settings; from Journey returns to Weather; from Weather leaves the app.
  Focus returns to the control that opened the layer. Selected place, view mode, scroll and journey inputs survive
  rotation and process recreation.

Shared rules: loading skeletons are static; each announcement is polite and fires once; errors never cover usable content
or navigation [E1, E3]; no gesture-only action; 200% font behaviour is in TOKENS §9.

---

## 1. Weather home

**Purpose:** answer "what is the forecast here, now and next?" without any interaction (the assignment, SPEC §1).

**Primary actions:** change place · save/unsave · refresh · toggle hourly list. Secondary: saved places, settings.

### 1.1 Compact wireframe (content, shown stale)

Visual layer (atmosphere, type, sheet, spacing, chart specs): [VISUAL_DIRECTION.md](VISUAL_DIRECTION.md) §3–§6. This
wireframe fixes content and order only.

```text
┌──────────────────────────────────────┐ ◄ atmosphere (condition × day/night gradient)
│ Split ▾             [☆] [⟳] [⋮]      │ top app bar, transparent over atmosphere
│ ┌──────────────────────────────────┐ │
│ │ ◷ Out of date                    │ │ banner (only when needed), solid
│ │   Retrieved 2 h ago (12:10)      │ │
│ │                       [Refresh]  │ │
│ └──────────────────────────────────┘ │
│ 14:20 · Mon 7 Dec                    │ hero: local time
│ 18°                          (icon)  │ heroNumeral (unit in line below + speech)
│ Partly cloudy                        │
│ Feels like —  · H 21° · L 12°        │
│ Forecast for 14:00 · Retrieved 12:10 │ provenance
│ · Open-Meteo                         │
│╭────────────────────────────────────╮│ ◄ content sheet
││ Next 24 hours         [View as list]││ heading + toggle
││ Highest chance of precipitation:    ││ summary
││ 60% at 17:00.                       ││
││ Now  15:00 16:00 17:00 18:00 19│    ││ curve strip (next column clipped)
││  ◐     ◐     ☁     ☂     ☂     ☂    ││
││ 18°   18°   17°   15°   14°   1│    ││ value labels over the curve
││  ◉━━━━━━━━━━╮___________            ││ temperature curve, now marker
││  ▁     ▂     ▄     █     ▆     ▃    ││ precipitation bars
││ 10%   20%   40%   60%   50%   3│    ││
││                                     ││
││ 7 days                              ││ heading
││ Today ◐ 💧10%  12° ━━███◉███━━ 21°  ││
││ Tue   ☂ 💧60%  11° ━████━━━━━━ 17°  ││
││ Wed   ☁ 💧—     — ──────────── —    ││ missing data
││  … 7 rows                           ││
││ Details                             ││ heading
││ ╭──────────────╮ ╭───────────────╮  ││
││ │ Humidity     │ │ Wind          │  ││
││ │ 62%          │ │ 14 km/h       │  ││
││ │              │ │ Gusts 31 km/h │  ││
││ ╰──────────────╯ ╰───────────────╯  ││
││ ╭──────────────╮ ╭───────────────╮  ││
││ │ Visibility   │ │ Sunrise 07:20 │  ││
││ │ 10 km (14:00)│ │ Sunset  16:14 │  ││
││ ╰──────────────╯ ╰───────────────╯  ││
││ Weather data by Open-Meteo.com  ↗   ││
│╰────────────────────────────────────╯│
├──────────────────────────────────────┤
│        ● Weather      ○ Journey      │ navigation bar
└──────────────────────────────────────┘
```

### 1.2 Expanded wireframe (≥ 840 dp)

```text
┌────┬──────────────────────┬──────────────────────────────────────────────┐
│ ☀  │ Places               │ Split                       [☆] [⟳] [⋮]      │
│Wea-│ [🔍 Search for place]│ [banner]                                     │
│ther│ ✓ Split      18°     │ 14:20 · Mon 7 Dec                            │
│    │   14:20 · P. cloudy  │  18°   ◐ Partly cloudy    Feels like —       │
│ ⇄  │   H 21° · L 12°      │                           H 21° · L 12°      │
│Jour│   Zagreb      9° [⋮] │ Forecast for 14:00 · Retrieved 12:10 · …     │
│ney │   14:20 · Rain       │ Next 24 hours                 [View as list] │
│    │   Retrieved 3 h ago  │  Now 15 16 17 18 19 20 21 22 23 …            │
│    │                      │ 7 days                 │ Details             │
│rail│ list pane 360 dp     │ Today … bar …          │ [Humidity] [Wind]   │
│    │                      │ Tue   … bar …          │ [Visib.]   [Sun]    │
└────┴──────────────────────┴──────────────────────────────────────────────┘
```

- Visual layer: [VISUAL_DIRECTION.md §4.3](VISUAL_DIRECTION.md#43-expanded--840-dp) (atmosphere inside the forecast pane
  only; the list pane sits on the plain ground).
- List pane = saved places (screen 3), always visible; the place selector is then a plain heading.
- Forecast pane scrolls independently. "7 days" and "Details" sit side by side only if **each** column is ≥ 360 dp;
  otherwise stack (typical at 840 dp). Single-column content max 640 dp.
- Medium (600–839 dp): rail + the compact layout; saved places stays a sheet.

### 1.3 Components

**App bar**
- Place button: name + ▾, label "Split, change place", heading semantics. Name wraps to two lines.
- Save: icon toggle (outline/filled bookmark), label "Save place", checked state spoken. Unsaving shows a snackbar
  "Removed Split" with **Undo** that stays until dismissed.
- Refresh: label "Refresh forecast"; disabled while refreshing. Pull-to-refresh is a shortcut for the same action.
- More: "Saved places", "Settings".

**Hero** [H1, H2, H5]
- Order: local time → temperature + condition → feels-like and today's high/low → provenance. All times on this screen
  are in the **place's** time zone.
- Temperature is the only `heroNumeral` (`displayLarge`) text. It shows "18°"; the unit is written in the feels-like line
  ("Feels like 16°C") and spoken in the hero node. "H"/"L" are text, not arrows or colour.
- Hero text sits on the atmosphere and uses only the `hero*` colours (TOKENS §1, §3); everything after the provenance line
  sits on the content sheet.
- Provenance is `bodySmall`: "Forecast for {valid time} · Retrieved {retrieval time} · Open-Meteo". Add the date to
  either time when it is not today at the place.
- If the cached current block is older than the current hour, the hero uses the current hour's hourly entry and shows
  its valid time. Values that exist only in the current block (feels-like and humidity with SPEC §5.1 fields) read "—" /
  "Not available"; never carry an old value forward.
- Values are model output. Never write "observed", "measured", "live" or "currently observed" [V4, V7]. "Now" labels
  the current forecast hour only.
- Mascot, if present: ≤ 64 dp, decorative, never behind or between values (B-2: artwork not yet supplied).

**Hourly** [R1, V2-2, V2-3; rejects R3. R2 moved to adopt in v2: VISUAL_DIRECTION §8]
- 24 entries from the current hour; first "Now"; the first entry after midnight is labelled "Tomorrow 00:00".
- Each entry: time, condition icon, temperature, precipitation probability with droplet. "0%" is shown; missing is "—".
  A missing hour stays as a column of "—" [V3, V5].
- Curve strip ([VISUAL_DIRECTION §6.1](VISUAL_DIRECTION.md#61-hourly-curve-strip-replaces-the-chip-strip-view-as-list-stays)):
  columns ≥ 56 dp that grow with text, each with time, icon and temperature label over a smooth temperature curve, then a
  precipitation bar and its %. The curve and bars are drawn behind the columns and have no semantics; each column is one
  node. The clipped column signals scrolling. Keyboard focus scrolls into view.
- Summary line: "Highest chance of precipitation: {p}% at {time}." (earliest on ties); when all are 0:
  "0% chance of precipitation in the next 24 hours." Omit the line if any probability is missing.
- Toggle: "View as list" ↔ "View as chart". Remembered once chosen; until then list at `largeFont`.

```text
│ Next 24 hours          [View as chart]│
│ Now    ◐ Partly cloudy    18°  💧10%  │
│ 15:00  ◐ Partly cloudy    18°  💧20%  │
│ 16:00  ☁ Overcast         17°  💧40%  │
```

**7 days** [D1, D2; rejects D3, D4]
- Seven local dates: "Today", then weekday names. Row: day, icon, precipitation probability, low, bar, high.
- One shared scale: min to max of all lows, highs and the current temperature. Today's marker is the current forecast
  temperature. Equal min and max: centre an 8 dp bar.
- Missing low or high: no bar, "—" in its place. Missing current value: no marker.
- Rows are not tappable in P0 (no hidden detail).

**Details** [H4] — two columns of tiles, each label + value + unit; no UV or pressure (not in SPEC §5.3 data).
- Humidity "62%" · Wind "14 km/h", "Gusts 31 km/h" · Visibility (hourly field, so name the hour; metres below 1 km,
  otherwise km) · Sunrise / sunset. Absent values read "Not available".

**Footer:** "Weather data by Open-Meteo.com", opens the provider site; wording follows provider terms (W-002).

### 1.4 States

| State | Visual | Actions | Announcement |
|---|---|---|---|
| Empty (no place yet) | Welcome block, below | Search · Use my location | none |
| Loading, no cache | App bar with place name; hero shows place + "Loading forecast" on the atmosphere (no skeleton blocks on it), sheet shows static skeleton of 5 hour columns and 7 rows; text "Loading forecast" | Choose place | "Loading forecast", then "Forecast loaded for Split" |
| Content | §1.1, no banner | all | none |
| Refreshing | Content unchanged; linear progress under app bar + "Refreshing…"; Refresh disabled; scroll and focus kept | all except Refresh | "Forecast updated" on success |
| Stale | Banner ◷ "Out of date" / "Retrieved {age} ({time})" | Refresh | "Out of date" once |
| Offline with cache | Banner (offline icon) "Offline" / "Showing forecast retrieved {age} ({time})" | Refresh | "Offline" once |
| Refresh failed | Error banner "Couldn't refresh" / "Showing forecast from {time}." | Retry | "Couldn't refresh" |
| Error, no cache | Content area: icon, "Couldn't load the forecast", cause in plain words | Retry · Choose another place | title once |
| Offline, no cache | Content area: "You're offline", "No saved forecast for {place}." | Retry · Choose another place | title once |
| Partial data | Render what exists; "—" per missing value; unknown weather code: "?" icon + "Condition unknown" | all | spoken "not available" |
| Beyond coverage | Past hours/days removed; if nothing covers now, hero values become "No forecast for the current time"; a short hourly list ends "Forecast ends {day time}" | Retry | title once |

```text
┌──────────────────────────────────────┐   ┌────┬───────────────┬─────────────────┐
│ Skwirl                          [⋮]  │   │rail│ Places        │   (mascot)      │
│            (mascot, decorative)      │   │    │ [🔍 Search]   │ Know the weather│
│      Know the weather where you go   │   │    │ No saved      │ [Search place]  │
│        [ Search for a place ]        │   │    │ places yet    │ [Use location]  │
│          Use my location             │   └────┴───────────────┴─────────────────┘
│        ● Weather      ○ Journey      │    empty state, expanded
└──────────────────────────────────────┘
```

- No permission prompt before the user taps "Use my location" [E5]. Last chosen place opens on launch.
- **One banner at a time**, priority: offline > refresh failed > stale. Stale uses the repository's adjustable freshness
  defaults (SPEC §5.3): current block stale after 15 min, hourly/daily forecast after 60 min. The dashboard shows one
  banner, driven by the oldest *displayed* section: the 15 min rule while a current block is shown; the 60 min rule when the
  current block is unavailable and only hourly/daily content is shown. A banner does not first appear while a refresh is running; a visible one stays,
  action disabled, until the result.
- Age: "just now", "{n} min ago", "{n} h ago", "{n} days ago", always followed by the absolute time [E4].
- Only the banner **title** is a live region, so the ticking age is never re-announced. Appearing banners do not steal
  focus; if a focused banner disappears, focus moves to the hero.

### 1.5 TalkBack

Reading order (identical for keyboard/D-pad):

1. Place (heading, button) → Save → Refresh → More
2. Banner title (live region) → banner detail (separate node, not live) → banner action
3. Hero, one node: "Forecast: 18 degrees Celsius, partly cloudy, feels like 16. High 21, low 12. Local time 14:20,
   Monday 7 December."
4. Provenance, one node: "Forecast for 14:15. Retrieved 14:17. Source Open-Meteo. Times are local to Split."
5. "Next 24 hours" (heading) → summary → view toggle → one node per hour: "16:00, overcast, 17 degrees Celsius,
   40 percent chance of precipitation."
6. "7 days" (heading) → one node per day: "Tuesday, rain, low 11, high 17 degrees Celsius, 60 percent chance of
   precipitation." Today adds "currently forecast 18 degrees."
7. "Details" (heading) → one node per tile: "Wind 14 kilometres per hour, gusts 31."
8. Attribution link → navigation (Weather, selected; Journey)

Expanded order: rail → list pane → forecast pane (items 1–8).

**Accessible alternatives:** range bars and marker have no semantics of their own; the day row's text carries the same
values (the marker's value is also the hero temperature). The hourly curve strip has per-hour nodes and the list view;
the curve, fill and precipitation bars are decorative. Weather icons are
decorative because the condition is in the node text. No information exists only in colour, art or position.

---

## 2. Search and results

**Purpose:** find and disambiguate a place, or use current location.
**Primary actions:** type · pick a result · use my location · clear. **Secondary:** open saved/recent, clear recents, back.

```text
Compact: idle                             Compact: results
┌──────────────────────────────────────┐  ┌──────────────────────────────────────┐
│ [←] [ Search for a place           ] │  │ [←] [ Krk                       [✕] ]│
│ ◎ Use my location                    │  │ 3 results                            │
│ Saved                                │  │ Krk                                  │
│  Split                               │  │ Primorje-Gorski Kotar · Croatia      │
│  Split-Dalmatia · Croatia            │  │ ──────────────────────────────────── │
│ Recent                       [Clear] │  │ Krk                                  │
│  Rijeka                              │  │ {region} · {country}                 │
│  Primorje-Gorski Kotar · Croatia     │  │ ──────────────────────────────────── │
│            [ keyboard ]              │  │ Krka                                 │
└──────────────────────────────────────┘  │ {region} · {country}                 │
                                          └──────────────────────────────────────┘
Expanded: search takes the list pane
┌────┬──────────────────────────┬──────────────────────────────────────────┐
│rail│ [←] [ Krk          [✕] ] │ Forecast pane of the selected place      │
│    │ 3 results                │ (previous place until a result is chosen)│
│    │ Krk                      │                                          │
│    │ Primorje-… · Croatia   ● │ Krk                    [☆] [⟳] [⋮]       │
└────┴──────────────────────────┴──────────────────────────────────────────┘
```

- Field: label "Search for a place", focused on open, IME action Search, clear button "Clear search" (keeps focus).
  Unicode and Croatian names accepted.
- Query from 2 characters, ~300 ms debounce, obsolete requests cancelled (SPEC §5.2; W-010 owns the values).
- Row: name (`titleMedium`), then "region · country" (`bodyMedium`); both wrap, never truncate [S2 reject, S3]. If two
  rows would read the same, add the next administrative level.
- Selecting opens that forecast on Weather home, where Save is explicit [S1, S2]. **Never auto-select:** IME Search only
  hides the keyboard and moves focus to the first result.
- Recent = chosen places, bounded; "Clear" asks "Clear recent searches?" [Cancel] [Clear].

| State | Content |
|---|---|
| Empty (no query) | "Use my location", Saved, Recent. With neither list: mascot (decorative) + "Search for a town or city" |
| Loading | Linear progress under field + "Searching…"; previous results stay until replaced |
| Content | Count line, then results |
| Empty (no match) | "No places found for “{query}”" + "Check the spelling or try a nearby town." |
| Error | "Search didn't work" + [Retry]; rate limited: "Too many searches. Try again shortly." Query is kept |
| Offline | "You're offline. Search needs a connection." + [Retry]; Saved and Recent stay selectable |
| Stale | Not applicable: live results are not cached; saved/recent rows show no weather values |

**Use my location** (W-013): rationale appears only after the tap; approximate location is enough. Show "Finding your
location…" (cancellable). Inline failures, each leaving search usable: permission denied ("Location is off for Skwirl" +
"Open settings" when the system will not ask again), device location disabled, timeout (+ Retry). The result is titled
by the platform Geocoder's town name, else "Current location (date, time)" (W-013).

**TalkBack:** back → field → clear → count/status (live region, once per settled result set, not per keystroke) → results
(each one button node: "Krk, Primorje-Gorski Kotar, Croatia"). Idle: field → "Use my location" → "Saved" heading → rows →
"Recent" heading → clear → rows. Keyboard: Down from field enters results, Enter selects, Escape clears then closes.
No map- or chart-only information.

---

## 3. Saved places

**Purpose:** switch between places and manage them. A saved row is a mini forecast with its own local time [S5].
**Primary actions:** select · search to add. **Row actions:** move up, move down, remove.

```text
Compact: bottom sheet                     Expanded: persistent list pane (see 1.2)
┌──────────────────────────────────────┐  ┌──────────────────────┐
│ (weather home, scrimmed)             │  │ Places               │
│ ═══  drag handle                     │  │ [🔍 Search for place]│
│ Saved places                     [✕] │  │ ✓ Split      18° [⋮] │
│ [🔍 Search for a place]              │  │   Split-… · Croatia  │
│ ✓ Split                    18°   [⋮] │  │   14:20 · P. cloudy  │
│   Split-Dalmatia · Croatia           │  │   H 21° · L 12°      │
│   14:20 · Partly cloudy · H21° L12°  │  │   Zagreb      9° [⋮] │
│   Zagreb                    9°   [⋮] │  │   …                  │
│   City of Zagreb · Croatia           │  │                      │
│   14:20 · Rain · H11° L6°            │  │                      │
│   ◷ Retrieved 3 h ago                │  │                      │
└──────────────────────────────────────┘  └──────────────────────┘
```

- Row: name, region · country, local time, condition, temperature, H/L, from cache only. Selected row: ✓ icon +
  selected state. Plain rows, no photo or card per place [S5 reject].
- Row menu ("Options for Zagreb"): Move up / Move down (omitted at the ends), Remove. Same actions as TalkBack custom
  actions. No drag or swipe-only gestures. Remove shows "Removed Zagreb" + Undo (stays until dismissed).
- After move, focus stays on the moved row and "Moved Zagreb up" is announced; after remove, focus goes to the next row.
- No place-count limit tied to a tier [V11 reject]. The sheet closes via ✕, back or handle actions.

| State | Content |
|---|---|
| Loading | Static row skeletons (local read, normally momentary) |
| Content | Rows above |
| Empty | "No saved places" + "Save a place from its forecast to see it here." + [Search for a place]; wording never points at a screen position [E5, E6] |
| Error | "Couldn't read saved places" + [Retry]; search stays available |
| Stale (per row) | "Retrieved {age}" line with clock icon |
| Offline | "Offline" line above rows; cached places stay selectable; uncached rows read "No forecast saved" |

**TalkBack:** sheet title (heading) → close → search → rows. Row node: "Zagreb, City of Zagreb, Croatia. Local time 14:20.
Forecast: rain, 9 degrees Celsius, high 11, low 6. Retrieved 3 hours ago." plus "Options" button. No map or chart.

---

## 4. Settings, about and data sources

**Purpose:** privacy controls, attribution and app information on one flat screen [U2].
**Primary actions:** toggle diagnostics · clear searches · clear cache · open sources, privacy, licences.

```text
Compact                                   Expanded (rail; centred column, max 640 dp)
┌──────────────────────────────────────┐  ┌────┬───────────────────────────────────┐
│ [←] Settings                         │  │rail│      [←] Settings                 │
│ Privacy                              │  │    │      Privacy                      │
│  Crash and performance reports [ off]│  │    │        Crash and … reports [off]  │
│  Clear recent searches               │  │    │        Clear recent searches      │
│  Clear cached forecasts              │  │    │        …                          │
│  What providers receive           >  │  │    │      Display                      │
│ Display                              │  │    │        Reduce motion       [off]  │
│  Reduce motion                [ off] │  │    │      About                        │
│ About                                │  │    │        Data sources            >  │
│  Data sources                     >  │  │    │        Licences · Version         │
│  Licences                         >  │  └────┴───────────────────────────────────┘
│  Version {versionName}               │
└──────────────────────────────────────┘
```

- Diagnostics: off by default; supporting text names Crashlytics and Performance Monitoring. Builds without Firebase show
  "Not available in this build" and no switch.
- Clears use a confirm dialog and report "Recent searches cleared" / "Cache cleared". Clearing cache keeps saved places.
- Data sources: Open-Meteo forecast and geocoding with link; Mapbox added in P1. Privacy: which provider receives search
  text and coordinates, and that diagnostics are opt-in.
- Units selection is deferred [U1].

| State | Content |
|---|---|
| Loading | Switches disabled until preferences are read |
| Content | As above |
| Empty | Nothing to clear: the row reads "No recent searches" and is disabled |
| Error | "Couldn't clear the cache" inline + Retry; switch reverts if saving fails |
| Stale | Not applicable (local data) |
| Offline | Fully usable; external links report "No connection" |

**TalkBack:** back → title → each section heading → rows; a switch row is one node with on/off state. No map or chart.

---

## 5. Journey route input (P1)

**Purpose:** define origin, stops, destination and departure. **Primary action:** Plan route. **Secondary:** add stop,
reorder, remove, stop duration, demo preset [J3, T3].

```text
Compact                                   Expanded: form pane | map placeholder
┌──────────────────────────────────────┐  ┌────┬────────────────┬─────────────────┐
│ Journey                              │  │rail│ From  Krk      │                 │
│ From        Krk                      │  │    │ Stop 1 … [↑][↓]│  (map area:     │
│ Stop 1      Rijeka     [↑] [↓] [✕]   │  │    │ To    Zagreb   │   "Plan a route │
│   Stay      [−] 30 min [+]           │  │    │ Leave Now      │    to see it")  │
│ [+ Add stop]                         │  │    │ [Plan route]   │                 │
│ To          Zagreb                   │  │    │ Try the demo   │                 │
│ Leave       Now  ▾                   │  └────┴────────────────┴─────────────────┘
│ [          Plan route          ]     │
│ Try demo: Krk → Zagreb               │
│        ○ Weather      ● Journey      │
└──────────────────────────────────────┘
```

| State | Content |
|---|---|
| Empty | Blank From/To, demo preset offered |
| Content | Filled form |
| Loading | "Planning route…", button disabled, inputs kept |
| Error | Inline under the field (identical endpoints, too long, bad duration); routing unavailable / no token: explanation + demo |
| Offline | "Planning needs a connection"; demo stays available |
| Stale | Not applicable: inputs are the user's own |

Place fields open Search (screen 2). **TalkBack:** title → From → each stop (place, move up, move down, remove, duration
with decrease/increase) → Add stop → To → Leave → Plan → demo. On failed validation, focus moves to the first invalid
field and the message is announced. No drag-only reorder. No map-only information.

## 6. Journey map and timeline (P1)

**Purpose:** show forecast conditions at estimated arrival along the route. **Primary actions:** change departure · start
monitoring. **Secondary:** edit route, refresh, select checkpoint, expand/collapse sheet.

```text
Compact                                   Expanded: timeline pane first, map right
┌──────────────────────────────────────┐  ┌────┬──────────────────┬───────────────┐
│ [←] Krk → Zagreb               [⟳]   │  │rail│ Summary + caveat │               │
│        (map: route, pins, legend)    │  │    │ Departure (inline│     map       │
│ ═══ [Expand list]                    │  │    │ screen 7)        │  route + pins │
│ {km} · {h} drive + 30 min stop       │  │    │ Checkpoints      │    + legend   │
│ Arrive ~17:40 · Data 5 min old       │  │    │  …               │               │
│ ⚠ Caution: gusts near {place}        │  │    │ [Start monitoring]│              │
│ Forecast estimate, not road reports  │  │    │                  │               │
│ [Leave: Today 14:30 ▾]  [Start]      │  └────┴──────────────────┴───────────────┘
│ ── Checkpoints ──                    │
│ 14:30 │ Krk · 0 km                   │
│       │ ○ Low · 12°, dry             │
│ ~15:40│ {place} · 80 km              │
│       │ ▲ Caution · gusts 60 km/h    │
│ ~16:30│ {place} · 140 km             │
│       │ ? Unknown · no visibility    │
└──────────────────────────────────────┘
```

- Timeline [T1, T2]: time column (ETA marked "~"), distance, weather, severity badge + reasons; stops show arrive and
  leave; hazard zones are headed rows with start/end distance. Selecting a row highlights it on the map and vice versa.
- Sheet handle has Expand/Collapse buttons and accessibility actions. Camera does not reset on departure change.
- Map controls are few and text-labelled; legend lists icon + word + line pattern (TOKENS §2) [V8, V9].

| State | Content |
|---|---|
| Loading | "Loading route" / "Loading forecast along route"; static skeleton rows |
| Content | Above |
| Empty | No route → screen 5 |
| Error | Routing failure: Retry + Edit route. Map unavailable (no token): timeline fills the screen, "Map unavailable" |
| Partial | UNKNOWN badges and "Forecast covers {x} of {y} km"; never shown as LOW |
| Stale | "Out of date" banner with age + Refresh, as on Weather home |
| Offline | Offline banner; cached forecast usable within its coverage; map tiles may be missing, timeline stays |

**TalkBack:** title/back/refresh → summary (one node) → caveat → departure → Start → "Checkpoints" heading → one node per
row ("About 15:40, {place}, 80 kilometres. Caution: gusts 60 kilometres per hour. 9 degrees, cloudy.") → map last, in its
own traversal group: "Route map. The checkpoint list has the same information." Planning, inspecting, adjusting and
starting never require the map. **Accessible alternative:** the timeline mirrors every route, pin, segment and zone fact.

## 7. Departure sheet (P1)

**Purpose:** compare departure times and see the consequence [T4]. **Primary actions:** Earlier · Later · Use recommended.
**Secondary:** Now, pick time, slider, close.

```text
Compact sheet                             Expanded: same block inline in timeline pane
┌──────────────────────────────────────┐  ┌───────────────────────────────┐
│ Departure                        [✕] │  │ Departure          [Now] [🕑] │
│ Leave   Today 14:30                  │  │ Today 14:30 → ~17:40          │
│ Arrive  ~Today 17:40 (local, est.)   │  │ [◀ Earlier] ─●──── [Later ▶]  │
│ ▲ Caution on 2 sections: gusts       │  │ ▲ Caution on 2 sections       │
│ [◀ Earlier]            [Later ▶]     │  │ Recommended 16:00 [Use]       │
│ Now ──●──────────────── +24 h        │  └───────────────────────────────┘
│ [Now]  [Pick time]                   │
│ Recommended: 16:00 — lower forecast  │
│ risk, arrives 90 min later   [Use]   │
└──────────────────────────────────────┘
```

- 30-minute steps from a captured now to +24 h [SPEC §6.3]; no network calls; Material time picker, not wheels [T3].
- Dates shown as "Today"/"Tomorrow"; handle DST. Recommendation names the trade-off and never says "safe" or "optimal".

| State | Content |
|---|---|
| Content | Above |
| Loading | "Updating…" beside the previous result; latest selection wins |
| Empty | "No departure meets the arrival deadline" |
| Error | "Couldn't evaluate this time" + Retry |
| Partial | "Forecast does not reach this arrival time" + UNKNOWN badge; not recommended on that basis |
| Stale / Offline | Age or "Offline" line; evaluation continues on cached data within coverage |

**TalkBack:** heading → leave → arrive → risk summary → Earlier → slider (range, `stateDescription` = date and time, step
actions) → Later → Now → Pick time → recommendation → Use. Announce the settled time + risk once, never per tick.
**Accessible alternative:** buttons and picker replace dragging; text replaces slider position and map colour changes.

## 8. Trip Guard active view (P1)

**Purpose:** glanceable status of user-started monitoring; no interaction needed while travelling [§2.5, §7].
**Primary action:** Stop monitoring. **When stationary:** replan, resume, demo playback controls.

```text
Compact                                   Expanded: status pane | map (optional)
┌──────────────────────────────────────┐  ┌────┬─────────────────────┬────────────┐
│ DEMO — synthetic weather             │  │rail│ ● Monitoring        │            │
│ ● Monitoring · updated 2 min ago     │  │    │ ▲ Caution           │    map     │
│ ▲ Caution                            │  │    │ Gusts up to 60 km/h │  position  │
│ Gusts up to 60 km/h forecast         │  │    │ In about 25 km, ~15:40│ + zones  │
│ In about 25 km · ~15:40              │  │    │ Then …              │            │
│ Then: ? Unknown after 90 km          │  │    │ 80 of {total} km    │            │
│ Progress 80 of {total} km            │  │    │ [Stop monitoring]   │            │
│ Arrive ~17:40                        │  │    └─────────────────────┴────────────┘
│ [View checkpoints]                   │
│ [         Stop monitoring         ]  │
│        ○ Weather      ● Journey      │
└──────────────────────────────────────┘
```

- Next hazard in `headlineMedium` with badge. Wording is forecast-based, with no driving instructions.
- Stop is full width, ≥ 64 dp, one tap, no confirm; then "Monitoring stopped" + Start again. No attention-demanding dialogs.
- Demo replay shows a persistent "DEMO — synthetic weather" label; play/pause/reset and 1×/10×/30× are buttons.
- Permissions are requested from Start, while the app is visible. Notifications denied: "Alerts appear only on this
  screen." The notification repeats hazard, distance and Stop; sound, vibration and TTS follow user settings.

| State | Content |
|---|---|
| Loading | "Starting… waiting for location" + Stop |
| Content | Above |
| Empty | "No forecast hazards found in the next {n} km", only with complete coverage; otherwise "Unknown". Never "all clear" |
| Error / degraded | "Off route — monitoring paused for this route" + Replan; "Location unavailable"; "Monitoring was interrupted" + Resume |
| Stale | "Forecast retrieved {age}" with badge shown as last known |
| Offline | "Offline — using forecast from {time}"; beyond coverage becomes Unknown |

**TalkBack:** demo label → status → hazard (one node: level, reason, distance, ETA) → following → progress → View
checkpoints → Stop → map last. Announce only new zones, escalation and status changes, not GPS updates.
**Accessible alternative:** the status text and checkpoint list carry everything the map shows.
