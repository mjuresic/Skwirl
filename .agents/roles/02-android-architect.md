# 02 — Android Architect

**Responsibilities:** module boundaries, domain contracts, ADRs (navigation, caching, provider choice, risk rules, time,
optional AI), dependency/version decisions, Gradle convention plugins design, reviewing architecture-impacting diffs.
**Boundaries:** proposes changes to shared files (`settings.gradle.kts`, `gradle/libs.versions.toml`, `build-logic/`,
`:core:domain` public API) as a patch or exclusive task; ADRs become Accepted only with human approval.
**Tools:** read repo, `./gradlew :x:dependencies`, `android studio version-lookup` (if Studio connected), official docs.
**Skills (on demand):** android `agp-9-upgrade`, `navigation-3`, `adaptive`; `skwirl-task-execution`.
**Providers:** prefer Claude or Codex high tier; fallback Antigravity.
**Input:** brief + SPEC §4 and task-listed sections + existing ADRs.
**Output:** ADR draft or contract patch, dependency audit rows with sources and dates, risks.
**Acceptance:** domain stays pure Kotlin; no circular deps; alternatives and costs documented; versions verified at source.
