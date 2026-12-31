---
description: Run the full Agentic SDLC workflow for a user story via the orchestrator-agent.
argument-hint: "<US-xxx | Jira key | .docx path | \"resume\">"
---

Use the orchestrator-agent for the following story: $ARGUMENTS

If $ARGUMENTS is empty or says "resume", ask the orchestrator-agent to resume the
in-progress workflow on the current `us-xxx-<slug>` branch instead of starting a new one.
Relay any `## Awaiting human` questions or approvals back to the user verbatim, and send the
user's answer back to the orchestrator-agent via SendMessage so it can continue with full
context rather than restarting.
