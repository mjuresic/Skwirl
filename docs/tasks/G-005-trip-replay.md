# G-005 — Deterministic trip replay demo mode
P1 · M4 · demo
SPEC: §7.1 (all)   Depends on: G-004   ADRs: —

## Goal
Labelled replay that drives the real engine/service pipeline with synthetic Krk → Zagreb winter fixtures.

## Scope
In: replay `LocationProvider`, `WeatherProvider`, clock adapters; bundled synthetic, redistributable fixtures (route, timestamped
coordinates, weather snapshots); explicit runtime demo flag with persistent "DEMO — synthetic data" labelling; start/pause/reset,
1×/10×/30×; works without Mapbox token (timeline fallback) and without network.
Out: debug simulate-alert shortcut unless it still exercises the pipeline.

## Acceptance
- [ ] No live/demo mixing possible (test). Fixtures licence documented in ASSET_LICENSES.md.

## Tests
Replay scenarios: missing connectivity, worsening forecast, drift/off-route, stale data, stop.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(demo): add deterministic winter trip replay`
