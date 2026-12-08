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

## Findings (2026-12-08)

### Root cause
1. With AGP built-in Kotlin, KSP 2.3.15 takes its `libraries` from the Kotlin compile task unfiltered, so its own
   `build/generated/ksp/<variant>/classes` output is on its input classpath. (Its other Android branch filters out KSP
   outputs and empty directories; read in the 2.3.15 plugin sources, `KspAATask.kt`.)
2. Gradle creates that directory before the task action. Since [ksp#3316](https://github.com/google/ksp/pull/3316)
   (in 2.3.15), an incremental run with nothing to process no longer deletes the outputs, so it stays, empty.
3. The next run snapshots one data file more than the previous one (debug `:app`: 94 → 95) for an identical path list.
   Kotlin 2.5.0's `ClasspathSnapshot.diff` only compares path lists before asserting equal counts, and throws.
4. The failed run writes no new snapshot, so it repeats until `clean`.

Six failures in the local Gradle daemon logs (two earlier worktrees, `:app` debug and release) each show exactly one added
data file with a 108-byte `output.bin`, which matches this. Sharing `~/.gradle` between worktrees is not needed; the
trigger is a dependency's classes changing while the classpath paths stay the same, with nothing to reprocess.

### Reproduction
Without editing the repo, an init script outside it adds an unused compiled class to `:core:domain`'s jar:

```groovy
// probe.init.gradle
def probeDir = System.getProperty("t014.probeDir")
allprojects {
    if (path == ":core:domain") tasks.matching { it.name == "jar" }.configureEach { from(probeDir) }
}
```

Change a field name in `Unused.java` before each run, then:

```bash
javac --release 17 -d "$PROBE_DIR" Unused.java
./gradlew :app:kspDebugKotlin :app:kspReleaseKotlin -I probe.init.gradle -Dt014.probeDir="$PROBE_DIR"
```

| Setup (after `clean` + one normal build) | Result |
|---|---|
| 2.3.15, no workaround | run 1 passes and leaves empty `classes` dirs; run 2 and 3 fail (`:core:data`, and `:app` once `:core:data` is unblocked) |
| 2.3.14, no workaround | 3 runs pass, no `classes` dirs |
| 2.3.15 with the workaround | 5 runs pass, no `classes` dirs; processors not reloaded on an unaffected change, generated files unchanged |

Adding and removing a library on `:app` (add, remove, add, remove) did **not** reproduce it, with or without the
workaround: a changed path list makes KSP rebuild fully.

### Fix
`build-logic/.../KspEmptyClassOutput.kt`, see ADR-0002. Incremental KSP stays enabled.

**Once per existing checkout:** one that already has an empty directory can still fail once. Run `./gradlew clean`, or
`find . -path '*/build/generated/ksp/*/classes' -type d -empty -delete`.

**Residual risk:** the cleanup runs only after a successful task action; a build cancelled or crashed inside a KSP task
could leave the directory. The same command recovers.

### Not covered
The `NoClassDefFoundError: …PluginEnabler` seen once in `:app:kspReleaseKotlin` is a different failure (class
initialisation inside the KSP worker). It was not reproduced or fixed;
[ksp#3057](https://github.com/google/ksp/issues/3057) (open) reports an initialisation error in the same class.
