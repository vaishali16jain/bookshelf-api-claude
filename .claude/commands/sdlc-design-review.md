---
description: Run Step 3 (Design Review) directly via the design-review-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the design-review-agent for the following story: $ARGUMENTS

Story folder: `<story-id>` is `US-<N>`, where N is the numeric part of the Jira key (SCRUM-10 -> `US-10`; never invent a different number). Artifacts live in `docs/<story-id>/` and nothing else under `docs/` is touched. Before starting, check whether that folder exists: if it does, list the artifacts present and stop with `## Awaiting human` asking whether to resume from the next missing or unfinished step or to rerun (a rerun overwrites that folder's files only after the human says so); if it does not, create it. Pass the folder path to the agent.

Review `docs/<story-id>/architecture.md` against `docs/<story-id>/requirements.md` as a senior reviewer, record
findings in `docs/<story-id>/design-review.md`, and update `docs/<story-id>/architecture.md` if the review surfaces
a needed change. No human approval gate at this step.

Do not commit per step (the single final commit is made by Step 8, see `.claude/rules/git.md`).
