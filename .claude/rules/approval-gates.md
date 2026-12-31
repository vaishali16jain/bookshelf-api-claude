# Approval Gate Rules

The Agentic SDLC workflow has three points where the human must explicitly sign off before the
workflow continues:

1. **Requirements approval** — after Step 1, before architecture begins.
2. **Implementation plan approval** — after Step 4, before implementation begins.
3. **Push / PR approval** — after Step 8, before `git push` or `gh pr create` runs.

Rules:

- Only an explicit approval statement counts. Acknowledgements like "ok", "continue", "next",
  or "looks good" are not approvals — if it's unclear whether the human approved, ask directly
  rather than assuming. Answers to clarifying questions, including question-dialog option picks,
  are not approvals of the resulting document.
- Every approval (and every waiver of a `fail`) is recorded durably by appending a row to
  `docs/approvals.md` with the human's verbatim words, in the commit named below. A
  conversation alone is not a record: after a restart, `/clear`, or compaction, a gate counts
  as approved only if its row exists there.
  - `requirements` row: in the Step 1 commit.
  - `plan` row: in the Step 4 commit (approve before committing), or a follow-up
    `US-xxx step 4: plan approval` commit.
  - `push-pr` row: in its own commit **before** `git push`, so it is part of the PR.
- Agents never approve on the human's behalf, and never merge a pull request themselves.
- The orchestrator-agent cannot ask the user directly. When a gate is reached it must stop and
  hand back to the main conversation with an `## Awaiting human` section (see
  `.claude/agents/orchestrator-agent.md`), and resume with full context once the answer comes
  back via SendMessage rather than restarting the workflow.
- Steps run directly via the per-step slash commands (e.g. `/sdlc-requirements`,
  `/sdlc-implementation-plan`, `/sdlc-pr`) follow the same gates — bypassing the orchestrator
  does not bypass human approval.
