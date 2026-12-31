---
description: Run Step 5 (Implementation) directly via the implementation-agent, bypassing the orchestrator.
---

Use the implementation-agent for the following story: $ARGUMENTS

Requires an approved `docs/impl-plan.md` for this story. If you cannot see an explicit human
approval of the plan, stop and ask before doing anything else. Implement the approved tasks,
keeping code, tests, and `docs/implementation.md` aligned with requirements, architecture,
and design-review decisions. Do not implement beyond the approved plan's scope.

When the agent reports `Status: complete`, commit its artifacts as
`US-xxx step 5: implementation` (see `.claude/rules/git.md`).
