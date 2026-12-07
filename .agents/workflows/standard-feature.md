# Workflow — Standard feature implementation

**Roles:** Lead → Feature Dev or Data Engineer (writer) → Independent Reviewer (other provider) → Lead integrates.

1. **Plan (lead, high tier, ~short):** confirm deps/gate; list `owns`; mark exclusive if shared paths needed; pick providers.
2. **Brief + worktree:** `.agents/templates/task-brief.md`; `git worktree add ../skwirl-wt/<T> -b squad/<T>-<prov> main`.
3. **Implement (writer, efficient tier):** TDD, checkpoints, uncommitted changes + `proposed_commits`, result JSON.
4. **Lead verification:** scope diff, rerun validation in worktree, commit on the task branch with `Implemented-by:` trailer. Fail ⇒ one repair attempt with the same writer (resume session),
   else re-brief to another provider from checkpoint.
5. **Review (other provider, read-only, high tier):** `review-brief.md` → `review-<n>.json`.
   `request_changes` ⇒ repair (same writer) ⇒ re-review. Max 2 rounds, then human decides.
6. **Integrate:** lead applies shared-change requests, writes approval request; on human approve: merge `--no-ff`, run gate,
   update PROGRESS, remove worktree.

**Done when:** acceptance met with evidence; review `approve`; gate green on main; PROGRESS updated.
