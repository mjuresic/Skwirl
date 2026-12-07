# Q-004 — Release validation, manifest audit, licences, secrets scan
P0 · M6 · release
SPEC: §4.1 bullets 5–6, §9 (manifest/exported audit, backup rules, licence inventory)   Depends on: T-010, G-007 (or W-020)   ADRs: —

## Goal
Minified release verified end-to-end; dependency licences and provenance listed; no secrets.

## Scope / Acceptance
- [ ] Release/review build smoke-tested on device (serialization, Room, Mapbox, optional integrations) — evidence recorded.
- [ ] Merged manifest audited (exported components, permissions minimal, no cleartext).
- [ ] Licence inventory generated (e.g. AboutLibraries or license report plugin — verify stable) and shown in Settings.
- [ ] Secrets scan over full history (`git log -p | grep -Ei 'pk\.|sk\.|AIza|BEGIN .*PRIVATE'`) clean.

## Validation
```bash
./gradlew qualityCheck assembleRelease assembleReview && $ANDROID_HOME/build-tools/37.0.0/aapt2 dump xmltree --file AndroidManifest.xml app/build/outputs/apk/review/*.apk | head -80
```

## Commit
`chore: add dependency licence inventory` · `fix: …` per issue
