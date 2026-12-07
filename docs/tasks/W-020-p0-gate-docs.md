# W-020 — P0 gate: README, TESTING, IMPLEMENTATION_STATUS
P0 · M1 · docs/gate
SPEC: §1.1, §10.3 bullets 3–4, §13 bullet 1, §12 "Definition of done"   Depends on: W-015, W-016, W-017, W-019, T-011   ADRs: 0003

## Goal
Close the P0 gate with evidence; reviewer can build from a fresh clone.

## Scope
In: README v1 (description, build/run, SDK/JDK, feature matrix P0 status, quality commands, attribution, limitations),
`docs/TESTING.md` (commands, matrix, actual results), `docs/IMPLEMENTATION_STATUS.md` (reviewer-facing summary from PROGRESS),
fresh-clone build check in a temp directory, P0 gate checklist in PLAN marked with evidence.
Out: screenshots not taken from the real app.

## Acceptance
- [ ] Fresh clone (`git clone . /tmp/...`) builds `assembleDebug` without local secrets.
- [ ] Every P0 row of SPEC §1.1 marked done with evidence or explicitly open (gate stays closed if any open).

## Tests
Fresh-clone build.

## Validation
```bash
git clone --quiet . "$TMPDIR/skwirl-fresh" && (cd "$TMPDIR/skwirl-fresh" && echo "sdk.dir=$ANDROID_HOME" > local.properties && ./gradlew qualityCheck assembleDebug)
```

## Commit
`docs: document setup, testing and P0 status`
