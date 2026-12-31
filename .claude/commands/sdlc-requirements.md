---
description: Run Step 1 (Requirements) directly via the requirements-agent, bypassing the orchestrator.
argument-hint: "<US-xxx | Jira key | .docx path | inline text>"
---

Use the requirements-agent for the following story: $ARGUMENTS

Story folder: `<story-id>` is `US-<N>`, where N is the numeric part of the Jira key (SCRUM-10 -> `US-10`; never invent a different number). Artifacts live in `docs/<story-id>/` and nothing else under `docs/` is touched. Before starting, check whether that folder exists: if it does, list the artifacts present and stop with `## Awaiting human` asking whether to resume from the next missing or unfinished step or to rerun (a rerun overwrites that folder's files only after the human says so); if it does not, create it. Pass the folder path to the agent.

The story may be a Jira key, a Confluence page, a `.docx` path, or inline text. Follow the
`docs/<story-id>/requirements.md` conventions already established in this repo. The human answers the
agent's clarifying questions; once the requirements are written, present them and ask the human to confirm or correct them
in conversation (a conversational check, not a recorded gate; see `.claude/rules/approval-gates.md`). The requirements file itself
is not committed per step.
