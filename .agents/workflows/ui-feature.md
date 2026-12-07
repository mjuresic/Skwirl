# Workflow — UI feature with visual validation

**Roles:** Lead → (UI/UX Designer if design gap) → Feature Dev → QA (screenshots) → Accessibility Specialist + Independent
Reviewer (other provider) → (UI/UX visual verdict) → Lead.

1. **Design check:** screen/state exists in `docs/design/SCREENS.md`? If not, a UI/UX Designer run (Mobbin where available)
   produces it first — no improvising designs in code.
2. **Implement:** as standard workflow; must include previews for every state, Compose UI tests with accessibility checks,
   screenshot tests when W-016 infra exists.
3. **Emulator validation (writer or QA):** skill `skwirl-visual-validation` → real screenshots matrix (light/dark, font 1.0/2.0,
   compact/expanded if relevant) into `<run>/shots/`, semantics dump. No screenshots ⇒ task not done (unless emulator
   unavailable: record `not_run` + blocker; lead decides).
4. **Parallel read-only reviews:** Independent Reviewer (code) and Accessibility Specialist (screenshots + semantics) — at most
   2 read-only runs concurrently. UI/UX Designer gives a visual verdict vs design for significant screens.
5. **Manual items for human:** TalkBack walkthrough script from the a11y specialist; human records outcome in ACCESSIBILITY.md.
6. **Integrate** as standard workflow.

**Done when:** screenshots attached and evaluated; a11y findings fixed or deferred with reason; code review `approve`.
