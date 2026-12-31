---
description: Run Step 8 (PR) directly via the pr-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the pr-agent for the following story: $ARGUMENTS

Write the PR description to `docs/pr.md` (real test evidence and a reviewer checklist) and
update `CHANGELOG.md` separately. Per `.claude/rules/approval-gates.md`, pushing the branch
and opening the PR is a human approval gate — stop and get explicit approval before running
`git push` or `gh pr create`.
