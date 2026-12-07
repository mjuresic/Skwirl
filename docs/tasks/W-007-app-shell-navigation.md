# W-007 — App shell: Navigation 3, adaptive scaffold, edge-to-edge
P0 · M1 · ui/architecture
SPEC: §2.4 para "Screen inventory", §3 bullets 2–3   Depends on: W-006, T-008   ADRs: new ADR "navigation"

## Goal
Typed navigation with two top-level destinations (Weather, Journey placeholder) that adapts to window size.

## Scope
In: Navigation 3 1.2.2 back stack with `@Serializable` keys and saved state, `lifecycle-viewmodel-navigation3`,
Material 3 adaptive nav suite (bottom bar compact / rail expanded), edge-to-edge insets, predictive back, process-death
restoration of back stack; Journey shows "coming soon" placeholder hidden behind a flag until P1.
Out: screen content.

## Acceptance
- [ ] Rotation/resizing/process death (`adb shell am kill` after backgrounding) restore destination.
- [ ] Nav items have labels + content descriptions; keyboard/D-pad traversal works.

## Tests
Compose UI test: switch destinations, back behaviour; state restoration test (`StateRestorationTester`).

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(app): add Navigation 3 shell with adaptive navigation`
