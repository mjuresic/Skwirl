# T-001 — Initialise Git repository and honest baseline history
P0 · M0 · chore
SPEC: §11, §11.1, §9 (secrets)   Depends on: —   ADRs: 0003

## Goal
The project is not a Git repository. Create one with a truthful baseline: the Android Studio template and the planning
docs as separate commits.

## Scope
In: `git init -b main`; harden `.gitignore` (`.kotlin/`, `/.idea/` except shareable files or entirely, `*.jks`, `*.keystore`,
`google-services.json`, `secrets.properties`, `local.properties`, `/build`, `captures/`); verify no secrets/binaries staged;
confirm git user identity with the owner (do not invent one).
Out: remotes, pushing, CI.

## Acceptance
- [ ] `git log` shows exactly: `chore: import Android Studio project template` then `docs: add agent workflow, plan and ADRs`
      (SPEC.md included in the docs commit or its own `docs: add product specification` commit — owner's choice).
- [ ] `local.properties`, `.gradle/`, `build/`, IDE caches are untracked.
- [ ] `git status` clean; PROGRESS updated (in the docs commit).

## Tests
None (no code). Build must still pass.

## Validation
```bash
git status --short && git check-ignore -v local.properties .gradle app/build
git ls-files | grep -Ei 'google-services|\.jks|local.properties' && echo "LEAK" || echo "ok"
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

## Commit
`chore: import Android Studio project template` · `docs: add agent workflow, plan and ADRs`
