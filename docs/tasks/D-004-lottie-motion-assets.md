# D-004 — Lottie MCP and motion asset evaluation (optional)
P2 · M5 · design (optional experiment)
SPEC: §2.3, §2.5 bullet "Motion"   Depends on: D-003, W-006   ADRs: —

## Goal
Decide whether any licensed Lottie animation is worth a dependency; otherwise use native Compose motion.

## Scope
In: discover a configured Lottie MCP (none configured on 2026-12-07 — check `claude mcp list` / Gemini settings). If available:
source/create candidate assets for welcome/empty/weather-mood; verify licence, attribution, size, offline packaging, Android
renderer compatibility, performance. Record provenance in `docs/ASSET_LICENSES.md`. If unavailable: log blocker and evaluate
native Compose motion only.
Out: adding `lottie-compose` for one trivial animation; perpetual offscreen animation.

## Acceptance
- [ ] Decision recorded (adopt with ≤N assets / reject) with evidence; ASSET_LICENSES.md updated for any asset.
- [ ] Static vector fallback + reduced-motion behaviour specified.

## Tests / Validation
If adopted, X-004 implements and tests. Docs only here.

## Commit
`docs: evaluate Lottie motion assets`
