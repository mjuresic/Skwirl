# CLAUDE.md

@AGENTS.md

## Claude Code specifics

- `docs/PROGRESS.md` is the source of truth, not chat history. Read SPEC.md by section only.
- As lead, use skill `skwirl-coordinate`; as worker, `skwirl-task-execution`; resuming/stopping, `skwirl-handoff`
  (Skwirl skills live in `.agents/skills/`, exposed to Claude via `.claude/skills/` once S-002 adds the adapter).
- MCP: Mobbin via the claude.ai connector (`mcp__claude_ai_Mobbin__*`, e.g. `search_screens`, `search_flows`); load it with
  ToolSearch and follow its tool descriptions (cite `mobbin_url`). No Lottie MCP yet.
- Orchestration: T3 Code is preferred (`docs/T3CODE_INTEGRATION.md`, native `delegate_task`); CLI workflow is fallback.
- Do not spawn subagents unless the user asks; cross-provider dispatch follows `docs/AGENT_WORKFLOW.md`.
- Headless worker runs use `--permission-mode plan` (read-only roles) or `acceptEdits` (writers, inside the task worktree).
