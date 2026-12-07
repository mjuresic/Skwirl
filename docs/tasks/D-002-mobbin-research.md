# D-002 — Mobbin MCP design research (mandatory)
P0 · M0 · design research (requires Mobbin MCP)
SPEC: §2.2, §2.4, §2.5 bullet "Journey map"   Depends on: —   ADRs: —

## Goal
Use the configured Mobbin MCP to study real screens/flows and turn them into actionable design principles.

## Scope
In: Claude only (claude.ai Mobbin connector): load via ToolSearch and call
`mcp__claude_ai_Mobbin__search_screens|search_flows|search_sections`, following the tool descriptions (cite `mobbin_url`). Queries: weather dashboard, hourly forecast,
city search/autocomplete, map with bottom sheet, journey/route timeline, alerts/warnings, adaptive tablet layouts, empty states.
Examine screens and flows, not thumbnails. Optionally save references to a Mobbin collection "Skwirl".
Record in `docs/DESIGN_RESEARCH.md` (Mobbin section): app + screen reference (as returned by the tool), pattern, principle
for Skwirl, adopt/reject. Agents without Mobbin MCP: do not attempt; log blocker in PROGRESS.
Out: pixel copying, competitor assets.

## Acceptance
- [ ] ≥6 query areas covered, each with ≥2 real references returned by the MCP and a principle.
- [ ] Section states the tool names actually called and date; failures/auth errors logged verbatim.
- [ ] If MCP unavailable: blocker logged, public permitted references used instead, explicitly labelled.

## Tests / Validation
Docs only. `git diff --check`.

## Commit
`docs: record Mobbin design references and principles`
