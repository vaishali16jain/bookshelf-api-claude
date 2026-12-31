---
description: Run Step 5 (Implementation) directly via the implementation-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the implementation-agent for the following story: $ARGUMENTS

Requires an approved `docs/impl-plan.md` for this story. If `docs/approvals.md` has no `plan` row for
this story, stop and ask before doing anything else. Implement the approved tasks,
keeping code, tests, and `docs/implementation.md` aligned with requirements, architecture,
and design-review decisions. Do not implement beyond the approved plan's scope.

When the agent reports `Status: complete`, commit its artifacts as
`US-xxx step 5: implementation` (see `.claude/rules/git.md`).
