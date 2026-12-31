# Approval Gate Rules

The workflow needs the human at these points. Nothing is written to an approvals file; an approval
exists only if the human said it explicitly in the main conversation.

1. **Step 1, requirements** — the human answers the requirements agent's clarifying questions.
   After the requirements are written, the agent presents them and asks the human to confirm or
   correct them. This is a conversational check, not a recorded gate.
2. **Plan approval** — after Step 4, before Step 5 (implementation) starts.
3. **Push / PR** — before `git push` or `gh pr create` (also enforced by `permissions` in
   `.claude/settings.json`).

A `fail` from Step 6 or 7 can be waived only by the human, in conversation; otherwise rework.

Rules:

- Only an explicit approval statement counts. Acknowledgements like "ok", "continue", "next",
  or "looks good" are not approvals; if unclear, ask directly. Answers to clarifying questions,
  including question-dialog option picks, are not approvals of the resulting document.
- Agents never approve on the human's behalf, and never merge a pull request.
- The orchestrator-agent cannot ask the user directly. At each gate it stops and hands back with
  an `## Awaiting human` section, then resumes via SendMessage with the human's answer. Its resume
  prompt to the subagent states that the human's approval was given in the conversation.
- Since nothing is recorded, after a restart, `/clear`, or compaction the orchestrator re-asks for
  the gate instead of assuming it was given.
- Steps run directly via the `/sdlc-*` slash commands follow the same gates.
