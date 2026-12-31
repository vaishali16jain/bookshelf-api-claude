---
description: Run Step 4 (Implementation Planning) directly via the planner-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the planner-agent for the following story: $ARGUMENTS

Turn the approved architecture and design-review notes into an ordered task breakdown in
`docs/impl-plan.md`. Per `.claude/rules/approval-gates.md`, this step ends with a human
approval gate — stop and ask for explicit sign-off on the plan before implementation starts.

Commit the plan as `US-xxx step 4: implementation plan` once the agent reports
`Status: complete` (see `.claude/rules/git.md`); the sign-off is still required before Step 5.

When the human gives an explicit approval statement (see `.claude/rules/approval-gates.md`),
record it with `node .claude/scripts/record-approval.js <US-xxx> plan approved "<verbatim words>"`
and commit the row with the Step 4 commit (approve before committing) or in a follow-up `US-xxx step 4: plan approval` commit. The next step checks for this row and stops without it.

