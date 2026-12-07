# Workflow — Technical research and experimental API evaluation

**Roles:** Lead → Technical Researcher (efficient, read-only, large-context provider preferred) → (Architect for decision) →
Lead. Spikes that need code: writer in a throwaway worktree branch `spike/<T>`.

1. **Questions + decision criteria** in the brief (what decision, which SPEC requirement, what would change the outcome).
2. **Research:** official sources first; findings table with URLs/dates; unknowns explicit.
3. **Spike (optional):** isolated worktree, never merged directly; extract only the decision + minimal code into a normal task.
4. **Decision:** ADR draft (Proposed) by architect/lead; human accepts.
5. **Cross-check (cheap):** a second provider reviews the findings table for unsupported claims when the decision is costly
   (dependency family, provider choice, alpha usage).

**Done when:** decision recorded with sources; spike branch deleted or parked; follow-up tasks added to PLAN by lead.
