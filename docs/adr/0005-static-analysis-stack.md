# ADR-0005 — Static analysis and formatting stack

**Status:** Proposed, finalised by T-005 (Detekt) and T-003 (Spotless). **Date:** 2026-12-07

## Context
SPEC §3.1/§4.1: Android Lint, Detekt (subject to verified compatibility), Spotless + ktlint, shared `.editorconfig`,
no overlapping rules, no core-toolchain downgrade to satisfy secondary tools. Audit: Detekt 1.23.8 is the newest
stable but targets Kotlin 2.0.x; Detekt 2.x is alpha-only (2.0.0-alpha.7) and is the line that supports AGP 9
built-in Kotlin.

## Decision
- Formatting: Spotless 8.12.0 + ktlint 1.8.0 (+ compose-rules ktlint ruleset), configured via `.editorconfig`.
- Lint: Android Lint on all Android modules, `abortOnError`, `warningsAsErrors` for selected checks, no baseline.
- Detekt: T-005 spikes 1.23.8 against the actual toolchain (plain + type resolution). If it runs without crashes or
  systematic false positives → adopt it, formatting rules disabled (ktlint owns style). If not → **defer Detekt**,
  record the exact error here, keep Lint + ktlint compose-rules, and add a backlog task to adopt Detekt 2.x when stable.
  Using 2.0 alpha requires an explicit owner decision recorded in this ADR.

## Consequences
Possible temporary absence of Detekt; mitigated by Lint + ktlint compose-rules. Single owner per concern prevents conflicts.
