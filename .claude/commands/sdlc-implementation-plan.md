---
description: Run Step 4 (Implementation Planning) directly via the planner-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the planner-agent for the following story: $ARGUMENTS

Story folder: `<story-id>` is `US-<N>`, where N is the numeric part of the Jira key (SCRUM-10 -> `US-10`; never invent a different number). Artifacts live in `docs/<story-id>/` and nothing else under `docs/` is touched. Before starting, check whether that folder exists: if it does, list the artifacts present and stop with `## Awaiting human` asking whether to resume from the next missing or unfinished step or to rerun (a rerun overwrites that folder's files only after the human says so); if it does not, create it. Pass the folder path to the agent.

Turn the approved architecture and design-review notes into an ordered task breakdown in
`docs/<story-id>/impl-plan.md`. Per `.claude/rules/approval-gates.md`, this step ends with a human
approval gate — stop and ask for explicit sign-off on the plan before implementation starts.

The plan is not committed per step; the sign-off is still required before Step 5. The approval is
given in the conversation and is not written to any file.
