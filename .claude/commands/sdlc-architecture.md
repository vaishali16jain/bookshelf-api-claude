---
description: Run Step 2 (Architecture) directly via the architect-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the architect-agent for the following story: $ARGUMENTS

Story folder: `<story-id>` is `US-<N>`, where N is the numeric part of the Jira key (SCRUM-10 -> `US-10`; never invent a different number). Artifacts live in `docs/<story-id>/` and nothing else under `docs/` is touched. Before starting, check whether that folder exists: if it does, list the artifacts present and stop with `## Awaiting human` asking whether to resume from the next missing or unfinished step or to rerun (a rerun overwrites that folder's files only after the human says so); if it does not, create it. Pass the folder path to the agent.

Requires the requirements in `docs/<story-id>/requirements.md` for this story, already confirmed or corrected by the human in conversation. If
that is unclear, ask before doing anything else. Design
the smallest requirement-driven change and update `docs/<story-id>/architecture.md`. No human approval gate
at this step — Step 3 (Design Review) checks the result next.

Do not commit per step (the single final commit is made by Step 8, see `.claude/rules/git.md`).
