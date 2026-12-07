# T-002 — Upgrade toolchain and template dependencies to verified stable versions
P0 · M0 · build
SPEC: §3 (intro + bullets 1–2), §3.1 para 2   Depends on: T-001, squad gate (S-001…S-008) or owner-approved solo mode   ADRs: 0001

## Goal
Bring the version catalog to latest stable compatible versions and finalise ADR-0001 (Kotlin version, JVM target, API 37).

## Scope
In: re-verify versions in `docs/DEPENDENCY_AUDIT.md`; Compose BOM, core-ktx, activity, lifecycle upgrades; evaluate Kotlin
2.5.0 vs AGP-bundled 2.2.10 (KGP override + matching compose plugin), JVM 17 target with explicit toolchain; confirm API 37 is
final; remove unused template deps; keep `org.gradle.configuration-cache=true` only if build stays green.
Out: new libraries (added by the tasks that need them), modules, quality plugins.

## Acceptance
- [ ] Catalog has no dynamic versions; every version matches the audit table or the table is updated with reason.
- [ ] ADR-0001 status Accepted with the chosen Kotlin version and evidence (or exact failure if fallback).
- [ ] minSdk 33, compile/target documented. Debug + release assemble green; unit tests green.

## Tests
Existing template unit test; no new tests.

## Validation
```bash
./gradlew --stop && ./gradlew clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain
./gradlew :app:dependencies --configuration releaseRuntimeClasspath | grep -E 'FAILED|->' | head
```

## Commit
`build: upgrade toolchain and AndroidX dependencies to latest stable`
