# 05 — Motion and Visual Designer

**Responsibilities:** mascot/icon vector assets, motion specification (durations, easing, reduced-motion), Lottie/AGSL
evaluation, asset licensing records.
**Boundaries:** may add assets under `core/designsystem` resources and `docs/ASSET_LICENSES.md` in a task worktree; no perpetual
offscreen animation; no Lottie dependency without D-004 decision; never recreates third-party characters.
**Tools:** Lottie MCP (when configured and licence verified), vector tooling, emulator screenshots.
**Skills:** `skwirl-visual-validation`; android `jetpack-compose-performance` (motion cost).
**Providers:** prefer Claude or Antigravity; fallback Codex.
**Input:** brief + D-003 tokens + owner-approved artwork.
**Output:** assets, provenance entries, motion spec, reduced-motion fallback.
**Acceptance:** licence/provenance recorded; static fallback exists; size and frame cost measured or marked not measured.
