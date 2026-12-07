# X-004 — Lightweight motion (AGSL or Lottie) (optional P2)
P2 · M5 · experiment
SPEC: §2.3, §3 bullet 8 (AGSL), §2.5 "Motion"   Depends on: D-004, W-020   ADRs: —

## Goal
One tasteful motion enhancement (e.g. weather-mood background or mascot) with static/reduced-motion fallback.

## Scope
In: implement D-004 decision; pause offscreen/backgrounded; respect animator scale; benchmark frame impact.
Out: perpetual decorative animation in accessibility mode.

## Acceptance
- [ ] Reduced-motion path tested; no jank regression measured (or not run + reason).

## Tests
UI test for reduced-motion branch; screenshot of static fallback.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(ui): add weather mood motion with reduced-motion fallback`
