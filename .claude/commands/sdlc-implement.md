---
description: Run Step 5 (Implementation) directly via the implementation-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the implementation-agent for the following story: $ARGUMENTS

Story folder: `<story-id>` is `US-<N>`, where N is the numeric part of the Jira key (SCRUM-10 -> `US-10`; never invent a different number). Artifacts live in `docs/<story-id>/` and nothing else under `docs/` is touched. Before starting, check whether that folder exists: if it does, list the artifacts present and stop with `## Awaiting human` asking whether to resume from the next missing or unfinished step or to rerun (a rerun overwrites that folder's files only after the human says so); if it does not, create it. Pass the folder path to the agent.

Requires a `docs/<story-id>/impl-plan.md` that the human explicitly approved in the main conversation. If you cannot
tell that happened, stop and ask for plan approval before doing anything else. Implement the approved tasks,
keeping code, tests, and `docs/<story-id>/implementation.md` aligned with requirements, architecture,
and design-review decisions. Do not implement beyond the approved plan's scope.

Code and tests are left uncommitted and do not commit per step (the single final commit is made by Step 8, see `.claude/rules/git.md`).
