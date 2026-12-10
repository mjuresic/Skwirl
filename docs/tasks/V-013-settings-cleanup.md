# V-013 — Settings: only Language and About, reachable from Journey too
P1 · M1 · ui   Depends on: V-012   ADRs: none expected (record any deviation in PROGRESS "Decisions")

## Goal
Owner (2026-12-10): keep only the **Language** and **About** groups in Settings. Legally required text goes behind
one "Data sources" row that opens a separate page, and only if the law requires it. Add a way into Settings from the Journey
tab, so changing the language no longer means going back to Weather.

## Scope
In:
- Settings shows Language and About only. Remove the Privacy group (diagnostics toggle, clear recent searches, clear
  cached forecasts) and the explanatory paragraphs.
  - If diagnostics is an opt-in consent (GDPR), removing the toggle must leave it off and send nothing. Confirm this in
    code first, and record the decision.
- "Data sources" row under About opens a plain, scrollable page. It holds the attributions the licences require:
  - Open-Meteo (CC BY 4.0);
  - OpenStreetMap (ODbL), OpenFreeMap/OpenMapTiles, FOSSGIS Valhalla ("fix the map");
  - OSRM demo or Mapbox;
  - the bundled font licences (OFL), if they are shown today.

  On-screen map and route credits stay where they are; the licences ask for them next to the data.
- A settings entry on the Journey tab: the same top-bar action Weather uses. It opens the same Settings destination
  (Navigation 3 back stack, back returns to Journey).
- EN + HR strings, and tests: a settings content test, Journey navigation to Settings and back, and the Data sources page.
  Re-record any golden that changes through Linux CI.

Out: new settings, theme switch, moving the language picker elsewhere.

## Acceptance
- [x] Settings shows exactly Language and About (with "Data sources").
- [x] Data sources lists every required attribution; nothing legally required was dropped.
- [x] Journey has a labelled Settings action; back returns to the trip with its state kept.
- [x] Diagnostics consent decision recorded; no data is sent without consent.
- [x] `qualityCheck` green; emulator check in HR.

## Outcome (2026-12-10)
Done on local `main`; evidence and decisions in `docs/PROGRESS.md` (V-013 row, Decisions log). Deviations: clear actions
left Settings (SPEC §9: search keeps "clear recent", the cache evicts itself); the Journey action is a gear button, not
Weather's overflow menu. Settings goldens were re-recorded locally; Linux CI is the source of truth if they differ.
