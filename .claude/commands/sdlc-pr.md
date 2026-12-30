---
description: Run Step 8 (PR) directly via the pr-agent, bypassing the orchestrator.
---

Use the pr-agent for the following story: $ARGUMENTS

Draft the PR description and `CHANGELOG.md` entry in `docs/pr.md`, including real test
evidence and a reviewer checklist. Per `.claude/rules/approval-gates.md`, pushing the branch
and opening the PR is a human approval gate — stop and get explicit approval before running
`git push` or `gh pr create`.
