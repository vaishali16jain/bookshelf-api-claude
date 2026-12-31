---
description: Run Step 8 (PR) directly via the pr-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the pr-agent for the following story: $ARGUMENTS

Write the PR description to `docs/pr.md` (real test evidence and a reviewer checklist) and
update `CHANGELOG.md` separately. Per `.claude/rules/approval-gates.md`, pushing the branch
and opening the PR is a human approval gate — stop and get explicit approval before running
`git push` or `gh pr create`.

When the human gives an explicit approval statement (see `.claude/rules/approval-gates.md`),
record it with `node .claude/scripts/record-approval.js <US-xxx> push-pr approved "<verbatim words>"`
and commit the row in its own commit **before** `git push`, so it is part of the PR. The next step checks for this row and stops without it.

The pr-agent stops with `## Awaiting human` after committing `docs/pr.md`. Relay that section to the
human, then send the answer back to the **same** pr-agent with SendMessage so it continues with the push.
