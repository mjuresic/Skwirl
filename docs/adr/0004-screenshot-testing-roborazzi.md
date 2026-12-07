# ADR-0004 — Screenshot testing with Roborazzi

**Status:** Proposed, finalised by W-016. **Date:** 2026-12-07

## Context
SPEC §10/§10.1 require screenshot regression via *compatible stable* tooling. Google's Compose Preview Screenshot
Testing plugin has only alpha releases (0.0.1-alpha16 on 2026-12-07). Candidates: Roborazzi 1.81.0 (Robolectric,
JVM, stable), Paparazzi 1.3.5 (layoutlib, stable).

## Decision
Use **Roborazzi** with Robolectric Native Graphics on the JVM: runs in credential-free CI without an emulator, works
with Compose semantics and Hilt-free composables, can capture previews. Pin fonts, locale, time zone, theme, font
scale and disable animations in fixtures.

## Alternatives rejected
Compose Preview Screenshot Testing (alpha); Paparazzi (layoutlib lags new AGP/compileSdk more often, weaker semantics
interop). Revisit if the Google plugin reaches stable.

## Consequences
Robolectric rendering differs slightly from devices; screenshots are regression evidence, not device fidelity proof.
