---
description: Run Step 1 (Requirements) directly via the requirements-agent, bypassing the orchestrator.
argument-hint: "<US-xxx | Jira key | .docx path | inline text>"
---

Use the requirements-agent for the following story: $ARGUMENTS

The story may be a Jira key, a Confluence page, a `.docx` path, or inline text. Follow the
`docs/requirements.md` conventions already established in this repo. Per
`.claude/rules/approval-gates.md`, this step ends with a human approval gate — stop and ask
for explicit sign-off on the requirements before treating the step as complete. After the
sign-off, commit `docs/requirements.md` as `US-xxx step 1: requirements` (see
`.claude/rules/git.md`).

When the human gives an explicit approval statement (see `.claude/rules/approval-gates.md`),
record it with `node .claude/scripts/record-approval.js <US-xxx> requirements approved "<verbatim words>"`
and commit the row with the Step 1 commit. The next step checks for this row and stops without it.

