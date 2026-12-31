---
description: Run the full Agentic SDLC workflow for a user story via the orchestrator-agent.
argument-hint: "<US-xxx | Jira key | .docx path | \"resume\">"
---

Use the orchestrator-agent for the following story: $ARGUMENTS

Story folder: `<story-id>` is `US-<N>`, where N is the numeric part of the Jira key (SCRUM-10 -> `US-10`; never invent a different number). Artifacts live in `docs/<story-id>/` and nothing else under `docs/` is touched. Before starting, check whether that folder exists: if it does, list the artifacts present and stop with `## Awaiting human` asking whether to resume from the next missing or unfinished step or to rerun (a rerun overwrites that folder's files only after the human says so); if it does not, create it. Pass the folder path to the agent.

If $ARGUMENTS is empty or says "resume", ask the orchestrator-agent to resume the
in-progress workflow on the current `us-xxx-<slug>` branch instead of starting a new one.
Relay any `## Awaiting human` questions or approvals back to the user verbatim, and send the
user's answer back to the orchestrator-agent via SendMessage so it can continue with full
context rather than restarting.
