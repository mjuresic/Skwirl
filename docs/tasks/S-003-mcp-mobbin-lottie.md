# S-003 — MCP availability: Mobbin per provider, Lottie evaluation
Squad · M00-B · research
SPEC: §2.2, §2.3   Depends on: S-001   ADRs: 0007

## Goal
Know exactly which provider can use Mobbin and whether a trustworthy Lottie MCP exists.

## Scope
In: Mobbin works in Claude Code (verify one `search_screens` call returns results); check whether Codex (`~/.codex/config.toml`
mcp servers) and agy (`.agents/mcp_config.json` / `~/.gemini/config/mcp_config.json`) can use it with official config — install
only with approval. Lottie: identify official/maintained MCP server(s), licence, auth, what data is sent, asset licence model.
Out: installing unreviewed MCP servers.

## Acceptance
- [ ] Table provider × MCP with verified status and evidence; Lottie decision (adopt/blocked) with sources.

## Validation
`claude mcp list`; recorded tool call outputs (summaries, not secrets).

## Commit
`docs: record MCP availability for design roles`
