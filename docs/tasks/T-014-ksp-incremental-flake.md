# T-014 — Incremental KSP snapshot failure in :app
P0 · build hygiene   Depends on: T-008   ADRs: 0002

## Goal
Incremental builds of `:app` never fail in KSP; local and CI builds are reproducible without `clean`.

## Evidence (2026-12-07/08)
Seen in two separate worktrees (W-002 repair, W-004 verification) on `:app:kspDebugKotlin` / `kspReleaseKotlin`:
`Number of loaded files in snapshots differs. Reported changed files: [~/.gradle/caches/9.9.3/transforms/…/output.bin]`.
`./gradlew clean` clears it. Once also `NoClassDefFoundError: …PluginEnabler` in `:app:kspReleaseKotlin` in a reused daemon.
Toolchain: AGP 9.5.3 built-in Kotlin, Kotlin 2.5.0, KSP 2.3.15, Hilt 2.61 + kotlin-metadata-jvm constraint, config cache on.

## Scope
Reproduce (e.g. switch branches/worktrees sharing `~/.gradle`, change a `:core:data` dependency, rebuild), find root cause
(KSP incremental classpath snapshotting with transformed artifacts; check KSP issue tracker), apply the narrowest fix
(e.g. `ksp.incremental.classpath=false` scoped, KSP upgrade, or documented workaround) and record it in ADR-0002/PROGRESS.

## Acceptance
- [ ] Reproduction steps documented, or "could not reproduce" with attempts listed.
- [ ] Fix or workaround verified by repeating the reproduction; `qualityCheck` green without `clean`.

## Validation
`./gradlew qualityCheck` twice across a dependency change, no `clean`.

## Commit
`build: fix incremental KSP snapshot failure`
