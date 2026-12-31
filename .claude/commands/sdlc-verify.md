---
description: Run Step 7 (Verify) directly via the verify-agent, bypassing the orchestrator.
argument-hint: "<US-xxx>"
---

Use the verify-agent for the following story: $ARGUMENTS

Generate and run the verification suite (unit, integration, functional, and documentation
checks) and record pass/fail evidence in `docs/verify.md`. Never report a check as passing
without having actually run it. No human approval gate at this step.

If any verification item fails, the agent must report `Status: blocked`. Otherwise commit the
artifacts as `US-xxx step 7: verify` (see `.claude/rules/git.md`).
