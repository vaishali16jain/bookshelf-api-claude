# Approval Log

Durable record of human approvals for the Agentic SDLC gates (see
`.claude/rules/approval-gates.md`). One row per approval, appended with
`node .claude/scripts/record-approval.js` in the commit named in `.claude/rules/approval-gates.md`. A gated step counts as complete only when its commit **and** its row exist here.

Gates: `requirements` (before Step 2), `plan` (before Step 5), `push-pr` (before push / PR),
`waiver` (human knowingly accepts a `fail` from Step 6 or 7).

| Story | Gate | Decision | Date | Approval quote (verbatim) |
| ----- | ---- | -------- | ---- | ------------------------- |
| US-106.1 | requirements | approved | 2026-12-31 | Chosen via question dialog (not typed): PUT duplicates "Allow it"; whitespace "Trim"; legacy rows "Startup backfill"; constraint "Name it, keep DB as is" |
| chore-open-review-items | push-pr | approved | 2026-12-31 | yes (in reply to: "commit these to the branch and update PR #4?") |
| US-10 | requirements | approved | 2026-12-31 | approved |
| US-10 | plan | approved | 2026-12-31 | approved |
