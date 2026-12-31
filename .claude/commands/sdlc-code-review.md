---
description: Run Step 6 (Review) directly via the code-review-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the code-review-agent for the following story: $ARGUMENTS

Peer-review the implementation against requirements, security, error handling, tests,
clarity, duplication, and dependency safety. Record findings in `docs/review.md`. No human
approval gate at this step.

If any checklist area is `fail`, the agent must report `Status: blocked`; do not proceed to
Step 7 until the human approves the rework or explicitly waives the failure. Otherwise commit
the artifacts as `US-xxx step 6: code review` (see `.claude/rules/git.md`).
