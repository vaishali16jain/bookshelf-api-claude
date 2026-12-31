---
description: Run Step 7 (Verify) directly via the verify-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the verify-agent for the following story: $ARGUMENTS

Story folder: `<story-id>` is `US-<N>`, where N is the numeric part of the Jira key (SCRUM-10 -> `US-10`; never invent a different number). Artifacts live in `docs/<story-id>/` and nothing else under `docs/` is touched. Before starting, check whether that folder exists: if it does, list the artifacts present and stop with `## Awaiting human` asking whether to resume from the next missing or unfinished step or to rerun (a rerun overwrites that folder's files only after the human says so); if it does not, create it. Pass the folder path to the agent.

Generate and run the verification suite (unit, integration, functional, and documentation
checks) and record pass/fail evidence in `docs/<story-id>/verify.md`. Never report a check as passing
without having actually run it. No human approval gate at this step.

If any verification item fails, the agent must report `Status: blocked`. Otherwise do not commit; do not commit per step (the single final commit is made by Step 8, see `.claude/rules/git.md`).
