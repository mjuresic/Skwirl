# D-001 — RainViewer competitive research
P0 · M0 · design research
SPEC: §2.1, §2.4   Depends on: —   ADRs: —

## Goal
Concrete, sourced observations from RainViewer that inform Skwirl's design, recorded in `docs/DESIGN_RESEARCH.md`.

## Scope
In: study https://www.rainviewer.com/ and /features.html (and /api.html, /terms.html for P3 radar feasibility): radar-first
interaction, temporal playback, location selection, forecast hierarchy, legends, alerts, map controls; observed vs forecast vs
nowcast. For each: observation, URL, access date, adopt/reject + reason.
Out: any use of their screenshots/assets in the app; API integration.

## Acceptance
- [ ] `docs/DESIGN_RESEARCH.md` has a RainViewer section with ≥8 concrete observations, each with URL + date + adopt/reject.
- [ ] Radar API terms summary (quota, attribution, caching, commercial) with "verified on <date>" or "could not verify".
- [ ] Only pages actually fetched are cited.

## Tests / Validation
Docs only. `git diff --check`.

## Commit
`docs: record RainViewer design research`
