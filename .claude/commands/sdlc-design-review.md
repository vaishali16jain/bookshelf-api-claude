---
description: Run Step 3 (Design Review) directly via the design-review-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the design-review-agent for the following story: $ARGUMENTS

Review `docs/architecture.md` against `docs/requirements.md` as a senior reviewer, record
findings in `docs/design-review.md`, and update `docs/architecture.md` if the review surfaces
a needed change. No human approval gate at this step.

When the agent reports `Status: complete`, commit its artifacts as
`US-xxx step 3: design review` (see `.claude/rules/git.md`).
