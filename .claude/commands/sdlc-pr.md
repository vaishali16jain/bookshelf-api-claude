---
description: Run Step 8 (PR) directly via the pr-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the pr-agent for the following story: $ARGUMENTS

Story folder: `<story-id>` is `US-<N>`, where N is the numeric part of the Jira key (SCRUM-10 -> `US-10`; never invent a different number). Artifacts live in `docs/<story-id>/` and nothing else under `docs/` is touched. Before starting, check whether that folder exists: if it does, list the artifacts present and stop with `## Awaiting human` asking whether to resume from the next missing or unfinished step or to rerun (a rerun overwrites that folder's files only after the human says so); if it does not, create it. Pass the folder path to the agent.

Write the PR description to `docs/<story-id>/pr.md` (real test evidence and a reviewer checklist) and
update `CHANGELOG.md` separately. Per `.claude/rules/approval-gates.md`, pushing the branch
and opening the PR is a human approval gate — stop and get explicit approval before running
`git push` or `gh pr create`.

When the human gives an explicit confirmation (see `.claude/rules/approval-gates.md`), make the single final commit
(code, tests, `CHANGELOG.md`, the story docs in `docs/<story-id>/`) **before** `git push`. The approval is not written to any file.

The pr-agent stops with `## Awaiting human` after writing `docs/<story-id>/pr.md` and updating `CHANGELOG.md` (nothing committed yet). Relay that section to the
human, then send the answer back to the **same** pr-agent with SendMessage so it continues with the push.
