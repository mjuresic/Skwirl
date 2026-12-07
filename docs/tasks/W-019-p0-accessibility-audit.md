# W-019 — P0 manual accessibility audit and fixes
P0 · M1 · accessibility
SPEC: §2.5 (all), §10 U1, §10.1 CUJ 6   Depends on: W-014, W-016, W-018   ADRs: —

## Goal
Real (not simulated) audit of P0 screens with recorded findings and fixes.

## Scope
In: TalkBack walkthrough (search → dashboard → hourly → saved places → settings), 200% font + largest display size,
dark/light, D-pad/keyboard, Switch Access if available, Accessibility Scanner, Android Studio UI Check on previews; record
device/OS, findings, fixes in `docs/ACCESSIBILITY.md`; fix issues (small commits).
Out: journey screens.

## Acceptance
- [ ] Every finding has status (fixed/deferred + reason). Untested AT listed honestly.
- [ ] Manual steps performed by a human or with tooling evidence; agents must not claim TalkBack was used unless it was.

## Tests
Add regression tests for each fixed issue where automatable.

## Validation
```bash
./gradlew qualityCheck connectedDebugAndroidTest
```

## Commit
`fix(a11y): …` per issue · `docs: record P0 accessibility audit`
