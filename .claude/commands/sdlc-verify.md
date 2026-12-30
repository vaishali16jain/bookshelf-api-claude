---
description: Run Step 7 (Verify) directly via the verify-agent, bypassing the orchestrator.
---

Use the verify-agent for the following story: $ARGUMENTS

Generate and run the verification suite (unit, integration, functional, and documentation
checks) and record pass/fail evidence in `docs/verify.md`. Never report a check as passing
without having actually run it. No human approval gate at this step.
