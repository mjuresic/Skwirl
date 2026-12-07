# Q-003 — Final accessibility audit (all shipped features)
P0 · M6 · accessibility
SPEC: §2.5, §10 U1, §10.1 CUJ 6, §13 demo bullet (TalkBack)   Depends on: G-007 (or W-019 if P1 not shipped)   ADRs: —

## Goal
Manual + automated audit across weather, journey and trip guard; demo script without vision/map gestures rehearsed.

## Scope / Acceptance
- [ ] `AccessibleWeatherAndJourney` semantic test suite green.
- [ ] TalkBack, 200% font, D-pad, Switch Access (if available), contrast/CVD checks recorded in ACCESSIBILITY.md.
- [ ] Findings fixed or deferred with reason.

## Validation
```bash
./gradlew qualityCheck connectedDebugAndroidTest
```

## Commit
`fix(a11y): …` · `docs: record final accessibility audit`
