# J-010 — Mapbox map rendering adapter with no-token fallback
P1 · M2 · platform/ui
SPEC: §6.1 para 2, §3 bullet 4 (Mapbox v11), §9 (tokens), §10 J4   Depends on: J-009   ADRs: routing provider

## Goal
Route, hazard segments, markers and selected checkpoint on Mapbox; schematic/timeline fallback without token.

## Scope
In: verify Mapbox Maps SDK + Compose extension latest stable and Maven access (secret downloads token may be required — keep
in `~/.gradle/gradle.properties`, never Git); GeoJSON sources + style layers for segments; fit bounds respecting sheet/insets;
camera not reset on data change; attribution; location puck only with permission; R8 keep rules; LeakCanary check.
Out: navigation.

## Acceptance
- [ ] Map and timeline agree (same model). Missing token → fallback, app usable.
- [ ] Map content descriptions/segments mirrored by timeline; map is not the only path.

## Tests
Unit tests for GeoJSON feature building; UI test of fallback; manual smoke on configured device (record or "not run").

## Validation
```bash
./gradlew qualityCheck assembleDebug assembleRelease
```

## Commit
`feat(journey): render route and hazards on Mapbox map`
