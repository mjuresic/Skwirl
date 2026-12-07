# D-005 — Mascot artwork and original app icon
P0 · M1 · design/assets (owner input required)
SPEC: §1 (mascot), §2.4 (original icon, mascot usage)   Depends on: D-003   ADRs: —

## Goal
Approved squirrel mascot vectors and an original adaptive launcher icon (incl. monochrome) in the repo with provenance.

## Scope
In: ask the owner for approved mascot artwork (none in repo on 2026-12-07). Convert to VectorDrawables (welcome, empty search,
weather mood variants as needed); adaptive icon foreground/background/monochrome; `docs/ASSET_LICENSES.md` entries.
If no artwork is supplied: create a simple original vector placeholder clearly marked as such, and keep the blocker open.
Out: recreating someone else's character; raster-only assets without need.

## Acceptance
- [ ] Mascot images are decorative (`contentDescription = null`) where they carry no information.
- [ ] Launcher icon passes lint (`IconLauncherShape` etc.); themed icon works on API 33.
- [ ] Provenance recorded.

## Tests / Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(ui): add Skwirl mascot and launcher icon`
