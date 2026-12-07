# Skwirl Accessibility Baseline & Test Plan

Accessibility is a P0 product requirement (`SPEC.md` §2.5, §10 U1, §10.1 CUJ 6), applied on every UI PR rather than audited at the end.

> **Scope & Status:** This document defines engineering targets, per-component Compose checklists, and the verification plan. **No automated or manual accessibility tests have been performed yet** (audits are scheduled in `W-019` and `Q-003`).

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

*No audits executed yet. Populate during `W-019` and `Q-003`.*

| ID | Screen / Component | Issue | Guideline (WCAG / Android) | Evidence | Severity | Status |
|---|---|---|---|---|---|---|
| — | — | — | — | — | — | — |

## 6. Untested Assistive Tech

As of this baseline, **no assistive technologies have been tested** against Skwirl builds. Explicitly untested:
- TalkBack (manual human walkthrough on API 33 & API 37)
- Switch Access & external switches
- BrailleBack / refreshable Braille displays
- Voice Access
- External hardware keyboard / D-pad navigation
- Color-vision deficiency / high-contrast physical device verification
- Screen-reader + TTS interaction during live Trip Guard alerts

## 7. Demo Script Outline — CUJ 6 (`AccessibleWeatherAndJourney`)

Manual TalkBack walkthrough demonstrating core flows without relying on vision or map gestures (deterministic fixture data):

1. **Search a city:** Focus Search field via TalkBack swipe/keyboard, enter a fixture city (e.g., *Krk*), listen for polite result count announcement, activate the merged city result row, and verify focus moves to the Weather dashboard city heading.
2. **Explore hourly & daily forecast:** Navigate by headings/swipes through the Weather hero (grouped temp/condition, no mascot focus stop), Hourly strip (or large-font vertical list alternative confirming times, temps, units, and missing-data labels), 7-day range bars (complete textual low/high equivalent), and Details grid.
3. **Change journey departure without map gestures:** Open Journey (e.g., *Krk → Zagreb* fixture), traverse the non-map checkpoint timeline/list reading ETAs, distances, and non-color hazard labels (including `UNKNOWN`), adjust departure using discrete **Earlier/Later** buttons or slider accessibility custom actions (or **Recommended departure**), and verify a single settled time + concise risk summary announcement without per-tick flooding.
