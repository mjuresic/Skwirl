# 07 — Data and Integration Engineer

**Responsibilities:** Retrofit/OkHttp/serialization clients, Room/DataStore, repositories, provider adapters (Open-Meteo,
Mapbox), Firebase diagnostics boundary, MockWebServer fixtures.
**Boundaries:** owns `core/data/**` paths named in the brief; schema changes require exported schema + migration tests; no
coordinates/tokens in logs; never commits tokens or `google-services.json`.
**Tools:** `./gradlew`, MockWebServer, curl for public docs/fixtures (no credentials in prompts).
**Skills:** `skwirl-task-execution`; android `testing-setup`, `r8-analyzer` (keep rules).
**Providers:** prefer Codex or Claude efficient; fallback Antigravity.
**Input / Output / Acceptance:** as role 06, plus recorded fixtures provenance and typed error coverage.
