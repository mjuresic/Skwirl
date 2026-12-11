# Skwirl Accessibility Baseline & Test Plan

Accessibility is a P0 product requirement (`SPEC.md` §2.5, §10 U1, §10.1 CUJ 6), applied on every UI PR rather than audited at the end.

> **Scope & Status:** W-019 reviewed the Weather screens in source and added automated checks; Journey shipped with its own semantics and ATF tests; Q-003 ran a 200 % text pass on device across both tabs. Section 5 records the findings and repairs. Section 6 lists the checks that still need a person.

## 1. Engineering Targets (No Conformance Claim)

Skwirl uses Android accessibility guidance and relevant **WCAG 2.2 AA** criteria as **engineering targets**, without claiming formal conformance or certification.

| Area | Engineering Target |
|---|---|
| Contrast | ≥ 4.5:1 normal text; ≥ 3:1 large text (WCAG 18pt / 14pt bold ≈ 24sp / 18.7sp bold) and meaningful controls/graphics in light, dark, and high-contrast themes. |
| Touch targets | ≥ 48dp × 48dp minimum interactive area with generous spacing; no drag-only or gesture-only hidden actions; no short response timeouts. |
| Text & display scaling | Support up to **200% font scale** and **largest display size**; reflow and scroll instead of clamping `fontScale`. Zero clipped temps, labels, or banners. |
| Non-colour encoding | Never convey severity, precipitation, or status by colour alone; pair colour with text labels and distinct icons/shapes (including `UNKNOWN`). |
| Focus & reading order | Logical TalkBack and D-pad/keyboard order; group related atoms (`mergeDescendants = true`); mark decorative art/mascot non-focusable; preserve focus across refresh, navigation, and sheets. |
| Reduced motion | Respect `Settings.Global.ANIMATOR_DURATION_SCALE` and offer a static/reduced-motion mode; no flashing, no motion-only info, pause decorative animation offscreen/backgrounded. |
| Descriptions & roles | Localized `contentDescription` for meaningful icons; `heading()` on section titles; explicit `Role` and `stateDescription` where state changes. |
| Live regions | Use `LiveRegionMode.Polite` for refresh completion, errors, and offline/stale transitions; never flood assistive tech on slider ticks or GPS updates. |

## 2. Per-Component Compose Checklist

Apply these rules to every composable in the Weather dashboard, Search, Journey, and Trip Guard flows.

### Weather Hero (Current Conditions)
- Mark city/location header with `semantics { heading() }`.
- Group current temperature, condition, feels-like, and high/low into logical focus stops (`Modifier.semantics(mergeDescendants = true) {}`) instead of fragmenting every number/symbol.
- Distinguish observed vs. forecast readings in spoken text; include units ("18 degrees Celsius").
- Mark decorative weather art and mascot with `contentDescription = null` (or `semantics { hideFromAccessibility() }`; `invisibleToUser()` is deprecated since Compose 1.8).
- Reflow layout at 200% font scale so hero temperature and condition never clip.

### Hourly Strip
- Section title uses `semantics { heading() }` plus a concise summary (e.g., "Next 24 hours, rain expected at 16:00").
- Each hour item merges time, condition, temp, and precip% (`mergeDescendants = true`) with explicit units and missing-data text (e.g., "Precipitation unavailable").
- Always offer a **"View as list" toggle**; default to the vertical list at large font scale (starting threshold `fontScale >= 1.5f`, untested) so items stay readable without cramped horizontal scrolling or clipping.

### Daily Range Bars (7-Day List)
- Each day row uses `mergeDescendants = true` (with `clearAndSetSemantics {}` on the visual range bar canvas) to expose a complete textual equivalent: day, condition, low/high temps with units, precip%, and missing-data text.
- Visual range bar meets ≥ 3:1 contrast against its track and never relies on colour alone or creates an unlabeled focus stop.

### Details Grid (Humidity, Wind/Gusts, Visibility, Sunrise/Sunset — per SPEC §5.3)
- Each metric tile uses `mergeDescendants = true` so label, value, unit, and qualitative rating where one exists (e.g. "Wind 25 km/h, gusts 48 km/h") read as one stop.
- Metric icons set `contentDescription = null` when the text label already conveys the metric.
- Reflow multi-column grid to fewer columns / single column at large font scale or compact widths without text truncation.

### Stale / Offline / Error Banners
- Annotate dynamic appearance/state changes with `semantics { liveRegion = LiveRegionMode.Polite }`.
- Pair status icon + plain-language text + colour (never colour alone); state data age/staleness explicitly.
- Retry/refresh action button has ≥ 48dp target, `Role.Button`, and descriptive label ("Retry weather refresh").
- Preserve focus cleanly when banners appear, dismiss, or recover.

### Search Field & Results
- Input field has an explicit label/placeholder; clear button has `contentDescription = "Clear search"` and ≥ 48dp target.
- Announce result count, empty state, or error state via `LiveRegionMode.Polite` once settled (not per keystroke).
- Each result row uses `mergeDescendants = true` and `Role.Button` (city, region, country in one stop); support hardware Enter/D-pad selection.
- Empty-state mascot uses `contentDescription = null`.

### Departure Slider
- Never drag-only: pair slider with discrete **Earlier / Later** buttons (≥ 48dp) or time picker, plus a **Recommended departure** action button.
- On the slider, expose range, `stateDescription`, and `customActions` (step earlier/later) via `semantics { }`.
- Suppress per-tick announcements during drag; announce final selected time and a concise risk summary once settled.

### Map & Checkpoint Timeline Alternative
- Provide a complete **checkpoint timeline/list** exposing checkpoint name, ETA, distance, weather, and hazard risk reasons.
- Users must be able to plan, inspect, adjust departure, and start/stop a journey without touching map pins or color-coded polylines.
- Encode every hazard level (including `UNKNOWN`) with text + distinct icon + colour.
- Use `isTraversalGroup = true` / `traversalIndex` if map overlays risk hijacking **TalkBack traversal** order. Keyboard/D-pad focus is separate: control it with `focusable`/`FocusRequester`/`focusProperties` and verify it independently.

### Alerts & Notifications (Trip Guard)
- Convey hazard type, severity, distance/ETA, and recommended action in text; never require audio, colour, or watching a moving map.
- Optional sound, vibration, and TTS respect user preferences and Android notification settings.
- Action buttons (acknowledge/stop) meet ≥ 48dp; avoid attention-demanding modal dialogs while travelling.

## 3. Test Methods

Automated checks complement — and **never replace** — manual screen-reader validation. Agents may inspect semantics trees and screenshots, but **never claim TalkBack or Switch Access testing occurred unless a human performed it**.

| Method | Type | What It Verifies |
|---|---|---|
| Compose UI tests (`enableAccessibilityChecks`) | Automated | Semantics tree, roles, headings, state descriptions, touch targets, and contrast on supported Compose test APIs Verified in W-006: `enableAccessibilityChecks` (ATF) is **inert under Robolectric** (all results NOT_RUN), so these checks run as instrumented tests (`:core:designsystem:connectedDebugAndroidTest`, API 34+ emulator) and are not part of `qualityCheck`; Robolectric tests cover semantics only. |
| Android Studio UI Check | Semi-auto | `@Preview` states across light/dark, font scales 1.0/1.5/2.0, compact/expanded widths, and contrast/truncation warnings. |
| Accessibility Scanner | Human-assisted | Touch target size, contrast ratios, and clickable label checks on emulator/device builds. |
| Manual TalkBack | Manual (human) | Swipe traversal, grouped summaries, polite announcements, focus retention on refresh/navigation, zero decorative stops. |
| 200% Font + Largest Display | Semi-auto / Manual | Reflow and zero clipping via `adb shell settings put system font_scale 2.0` (restore to `1.0` after) + largest display size. |
| Keyboard / D-pad | Manual / Instrumented | Tab/arrow/Enter/Escape traversal, visible focus indicators, no focus traps. |
| Switch Access | Manual (human) | Linear/group scanning across search, forecast, and departure controls without drag gestures or short timeouts. |

## 4. Device & Configuration Matrix

| Dimension | Required Configurations |
|---|---|
| Android API | **API 33** (minSdk) and **API 37** (available emulator; also latest stable API when available) |
| Theme | Light, Dark, High-contrast text (where supported) |
| Font & Display | Font scale `1.0`, `1.5`, `2.0`; default & largest display size |
| Layout & Motion | Compact phone & Expanded/landscape; default motion & reduced motion (`animator_duration_scale = 0`) |

## 5. Findings Log

### W-019 · 2026-12-09

Source baseline `0c3b19a96c219e449ab044533f6f9a51fcc41d23`. Main at review time was `1a55d0ccf17dc095d71d150ecf135524186c30ca`, which adds the device blocker note. The lead’s validation of the initial W-019 branch is recorded below.

| Existing evidence | Coverage |
|---|---|
| Connected Accessibility Test Framework (ATF) checks | API 37 results recorded in PROGRESS include design-system checks (W-006), Dashboard/Search ATF (17/17 in W-011), and W-018 connected feature tests (29/29, including Settings ATF coverage). The suites cover selected fixtures and actions. |
| Robolectric Compose semantics | Dashboard, Search, Saved places, Settings, and Welcome have fixture coverage for labels, headings, grouped rows, toggle states, live regions, or touch bounds. Saved places tests also exercise move/remove custom actions. |
| 200% font and dark goldens | W-016 and W-018 record baseline verification for Weather states, Search, Saved places, location flows and Settings. Fixtures use reduced motion. |
| Keyboard tests | Search exercises keyboard-only interaction. Dashboard tests exercise focus across Search and refresh. Saved places tests cover focus after row actions. Earlier shell D-pad checks are recorded in W-007. |
| W-019 validation | Lead results for the initial W-019 branch: `qualityCheck assembleDebug` and androidTest compilation exited 0. No goldens changed. Connected API 37 results: feature 29/29, app 11/13. A held UiAutomation session blocked `locationPermissionDenied` (B-11). Round 1 repair: lead gate `qualityCheck assembleDebug` + androidTest compile exit 0, no goldens changed; mutation check — removing `onClick` from `buttonLabel` fails 3 tests. |

| Screen | Checklist observations from source |
|---|---|
| Dashboard | Refresh and overflow icons are labelled. The place and forecast sections expose headings. The selector and attribution use 48 dp minimum-height targets. Hourly view changes have labelled actions. Text and icons convey forecast and freshness states, and load and refresh announcements are polite. Motion tokens gate decorative and entrance effects. The hero mascot (V-003) is a button labelled "Skwirl the squirrel" with the click label "chat". Its replies replace the remark and are announced through a polite live region while it chats; the squash and spin are skipped under reduced motion. |
| Search | The field, Back and Clear search are labelled. Results are grouped buttons and section or status headings are marked. Material controls and full-width result rows provide the touch targets. Settled results and offline/error updates are polite. Search transitions and row motion respect reduced motion. |
| Saved places | The sheet title is a heading and Close, Search and row options are labelled. Rows expose move and remove custom actions. The bookmark exposes saved/not-saved state. Offline, stale and relative age are conveyed in text. Row-change announcements are polite and row animations respect reduced motion. |
| Settings | Back is labelled and sections have headings. The diagnostics row uses a single switch with platform on/off state. Large row targets, descriptive disabled text, and polite inline failure messages are present. |
| Welcome | The title is a heading. Search and location controls use visible labels and Material button targets. Art, including the V-002 welcome meadow, is decorative (it plays once, for under 5 s, and not under reduced motion), location feedback uses text and polite semantics, and progress motion respects reduced motion. |

| ID | Screen / Component | Issue | Guideline | Evidence | Severity | Status |
|---|---|---|---|---|---|---|
| W-019-1 | Dashboard → Saved places | The overflow bypassed keyboard focus restoration. The selector's search return hook also lacked a sheet close trigger. | WCAG 2.4.3 Focus Order | Both entry points now wait for the sheet to close and the dashboard window to regain focus. Compose regressions cover both Close paths and check that the overflow’s pending sheet focus is discarded when navigating away from Dashboard. | Moderate | Fixed in code. Device keyboard and AT focus verification pending. |
| W-019-2 | Dashboard attribution | The merged node repeated the attribution label. Clearing duplicate semantics also removed the click action needed by Switch Access. | WCAG 4.1.2 Name, Role, Value | The row exposes one annotated label, a button role and a labelled semantic click action. Compose regressions check the link span and exercise the browser error path through that action. | Moderate | Switch Access path fixed in code. TalkBack and Switch Access activation remain device-unverified. |
| W-019-3 | Search and Settings | Search Retry, Clear recent searches and Settings inline Retry exposed descriptive labels alongside generic child text. | WCAG 4.1.2 Name, Role, Value | Compose regressions check that the descriptive labels remain operable and the generic text is absent from the merged node. | Minor | Fixed in code. |
| W-019-4 | Settings data source links | Multiline link rows expose a button role. | WCAG 4.1.2 Name, Role, Value | Settings has distinct title and URL lines and tests for the full spoken label. | Minor | Deferred. Changing the shared row needs a layout and AT pass for the displayed title, URL, and single action. |
| W-019-5 | Shared banner and error actions | Descriptive content descriptions can coexist with visible action labels where callers set both. | WCAG 4.1.2 Name, Role, Value | `SkwirlAction.actionSemantics` serves shared banner and error controls with different label and state combinations. | Minor | Deferred. Audit callers and verify refresh, disabled and large-text layouts together. |
| W-019-6 | All P0 screens | Traversal, announcements, focus, contrast and clipping across the real device matrix still need verification. | SPEC §2.5 | Designated API 37 emulator device session is held by another session (B-11). | Release gate | Deferred until the human device pass. |

Round 1 changed no goldens. Golden verification for the repair is pending.

### Q-003 · 2026-12-11 · 200 % text pass

Device: API 37 emulator (`sdk_gphone16k_arm64`), system text size at its largest step (200 %, the `font_scale 2.0` row of
§4), light theme, English. Driven with screenshots and the accessibility tree; no screen reader was used. Covered:
Welcome, Dashboard, Search, Settings, Data sources, Journey form, Saved trips sheet and the full Krk → Zagreb route result.

| ID | Screen / Component | Issue | Guideline | Fix and evidence | Severity | Status |
|---|---|---|---|---|---|---|
| Q-003-1 | Dashboard title | A long place name beside three actions broke mid-word ("Zada" / "r"). | WCAG 1.4.4 Resize Text | `WholeWordsAutoSize` keeps the title's size and wraps between words; only a word wider than the line steps the size down (to 16 sp at most). `WholeWordsAutoSizeTest`. | Moderate | Fixed, seen on device. |
| Q-003-2 | Journey outlined and tonal buttons | Fully rounded pills ran two- and three-line labels into the 50 % curve. | WCAG 1.4.4 Resize Text | `JourneyButtonShape`: the corner radius is half of the 48 dp touch target, so one line still looks like a pill. | Minor | Fixed, seen on device. |
| Q-003-3 | Route summary tiles | Distance and Driving side by side broke "Distanc" / "e" and "184" / ".5 km". | WCAG 1.4.10 Reflow | At large font the tiles stack, as Weather's details do. `JourneyLargeTextTest`. | Moderate | Fixed, seen on device. |
| Q-003-4 | Smart Departure option | The "Leave · arrive" line beside the risk badge broke "arri" / "ve". | WCAG 1.4.10 Reflow | At large font the badge sits under the times. | Moderate | Fixed, seen on device. |
| Q-003-5 | Along the way chips | Fixed 92 dp chips cut names to "S…" and split "3:21 AM" over four lines. | WCAG 1.4.4 Resize Text | Chip width scales with the font scale (184 dp at 200 %); the strip already scrolls sideways. `JourneyLargeTextTest`. | Moderate | Fixed, seen on device. |
| Q-003-6 | Data sources | "Open-Meteo.com" is one token wider than the line at 200 %, so it wraps inside the domain. | WCAG 1.4.10 Reflow | Nothing is clipped and the page scrolls; a domain cannot wrap between words. | Minor | Accepted. |

Not covered by this pass: dark theme and largest display size at 200 % text, API 33, and every screen-reader item in §6.

## 6. Untested Assistive Technology

The designated API 37 emulator's device session was unavailable to agents. TalkBack, Switch Access and Voice Access were installed on the emulator image but not exercised. An owner or human pass is required before submission.

- TalkBack on API 37 and API 33, including focus after closing Saved places and a single announcement for the attribution link.
- Switch Access and external switches.
- TalkBack and Switch Access activation of the attribution link and the `buttonLabel` controls (Search Clear recent searches, Search Retry and Settings inline Retry).
- Voice Access.
- Accessibility Scanner on-device.
- Physical keyboard / D-pad on device, including close button, Back and scrim dismissal from both Saved places openers.
- API 33 device matrix: light/dark, high contrast and largest display size. 200 % text was checked in light theme on API 37 (Q-003). Android Studio UI Check is also pending.
- Refreshable Braille displays, physical color-vision checks, and screen-reader interaction with Trip Guard TTS.

For the P0 human pass, start at Welcome, search for a fixture city, inspect dashboard headings and switch hourly views. Open and dismiss Saved places from both controls, try reorder and remove, then open Settings and inspect the diagnostics switch and data source labels. Repeat with the required font and display configurations and record the device, API level and observed result.

## 7. Demo Script Outline — CUJ 6 (`AccessibleWeatherAndJourney`)

Manual TalkBack walkthrough demonstrating core flows without relying on vision or map gestures (deterministic fixture data):

1. **Search a city:** Focus Search field via TalkBack swipe/keyboard, enter a fixture city (e.g., *Krk*), listen for polite result count announcement, activate the merged city result row, and verify focus moves to the Weather dashboard city heading.
2. **Explore hourly & daily forecast:** Navigate by headings/swipes through the Weather hero (grouped temp/condition, no mascot focus stop), Hourly strip (or large-font vertical list alternative confirming times, temps, units, and missing-data labels), 7-day range bars (complete textual low/high equivalent), and Details grid.
3. **Change journey departure without map gestures:** Open Journey (e.g., *Krk → Zagreb* fixture), traverse the non-map checkpoint timeline/list reading ETAs, distances, and non-color hazard labels (including `UNKNOWN`), adjust departure using discrete **Earlier/Later** buttons or slider accessibility custom actions (or **Recommended departure**), and verify a single settled time + concise risk summary announcement without per-tick flooding.
