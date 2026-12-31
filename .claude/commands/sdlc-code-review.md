---
description: Run Step 6 (Review) directly via the code-review-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the code-review-agent for the following story: $ARGUMENTS

Story folder: `<story-id>` is `US-<N>`, where N is the numeric part of the Jira key (SCRUM-10 -> `US-10`; never invent a different number). Artifacts live in `docs/<story-id>/` and nothing else under `docs/` is touched. Before starting, check whether that folder exists: if it does, list the artifacts present and stop with `## Awaiting human` asking whether to resume from the next missing or unfinished step or to rerun (a rerun overwrites that folder's files only after the human says so); if it does not, create it. Pass the folder path to the agent.

Peer-review the implementation against requirements, security, error handling, tests,
clarity, duplication, and dependency safety. Record findings in `docs/<story-id>/review.md`. No human
approval gate at this step.

If any checklist area is `fail`, the agent must report `Status: blocked`; do not proceed to
Step 7 until the human approves the rework or explicitly waives the failure. Otherwise do not commit; do not commit per step (the single final commit is made by Step 8, see `.claude/rules/git.md`).
