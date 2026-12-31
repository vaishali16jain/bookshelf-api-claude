---
description: Run Step 2 (Architecture) directly via the architect-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the architect-agent for the following story: $ARGUMENTS

Requires approved requirements in `docs/requirements.md` for this story. If
`docs/approvals.md` has no `requirements` row for this story, stop and ask before doing anything else. Design
the smallest requirement-driven change and update `docs/architecture.md`. No human approval gate
at this step — Step 3 (Design Review) checks the result next.

When the agent reports `Status: complete`, commit its artifacts as `US-xxx step 2: architecture`
(see `.claude/rules/git.md`).
