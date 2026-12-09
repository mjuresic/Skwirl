# J-008 — Journey planner input UI and state holder
P1 · M2 · ui
SPEC: §6.1 para 1, §2.4, §2.5 "Journey map"   Depends on: J-007, W-011   ADRs: navigation

## Goal
Create `:feature:journey`; origin/waypoints(with stop durations)/destination input with validation; enable Journey tab.

## Scope
In: place pickers reusing search, ordered waypoints with accessible reorder actions, stop duration input, validation messages,
preset button, plan action, loading/error/routing-unavailable states, previews. Store only journey inputs through a primitive Android saved-state codec. Reconstruct them after process death.
Out: map (J-010), slider (J-012).

## Acceptance
- [ ] Fully operable with TalkBack and keyboard; no drag-only reorder.

## Tests
State holder tests (validation and saved-state round trips including malformed input), Compose UI tests with a11y checks.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(journey): add route input planner`
