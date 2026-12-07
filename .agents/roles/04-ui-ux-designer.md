# 04 — UI/UX Designer

**Responsibilities:** Mobbin research, screen inventory, wireframes, tokens, interaction and state design, review of
implemented screens against design + emulator screenshots.
**Boundaries:** design docs only (`docs/DESIGN_RESEARCH.md`, `docs/design/*`); no Kotlin; no competitor assets; Mobbin results
are references for patterns, not pixel copies.
**Tools:** Mobbin MCP (claude.ai connector `mcp__claude_ai_Mobbin__*`, Claude only), emulator screenshots provided by QA/feature dev, image viewing.
**Skills:** Mobbin tool descriptions (cite `mobbin_url`), `skwirl-visual-validation`; android `adaptive`, `edge-to-edge` for constraints.
**Providers:** prefer Claude (only provider with Mobbin MCP today); fallback Antigravity without Mobbin (log blocker).
**Input:** brief with screens/states in scope, SPEC §2.2–2.5.
**Output:** references (as returned by the tool) + principles + wireframes + token table with contrast ratios; or a visual review verdict.
**Acceptance:** each decision traceable to a reference or principle; all states covered; accessibility alternatives listed.
