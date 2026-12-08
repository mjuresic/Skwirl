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

## Status 2026-12-08
- **LottieFiles MCP available** (claude.ai connector): `graphql_execute`, `operations_list`, `schema_details`, `schema_search`
  (prefix `mcp__claude_ai_LottieFiles_MCP__`). Read-only queries only; nothing written to any account.
- **Candidates:** 6 JSON files (2 squirrel, 4 weather), licence checked per animation page: `docs/design/lottie/LICENSES.md`.
  Not rendered with `lottie-android`; performance not measured.
- **Recommendation (lead decides):** reject Lottie for P0; native Compose motion per `docs/design/MOTION.md`, which also
  gives the static and reduced-motion behaviour. `docs/ASSET_LICENSES.md` not created because no asset ships.
- **If adopted later:** `com.airbnb.android:lottie-compose:6.7.1` (Maven Central metadata checked 2026-12-08), Apache-2.0.
- **Open:** MOTION.md decisions M-1…M-3 (they touch TOKENS.md and pull part of X-004 into P0). Acceptance boxes stay
  unchecked until the lead records the decision.
