---
name: design-review-skill
description: "Use for Step 3 design review of Bookshelf API architecture before production code. Reviews docs/<story-id>/architecture.md against docs/<story-id>/requirements.md, identifies risks and gaps, documents findings in docs/<story-id>/design-review.md, and updates architecture when needed."
---

# Design Review Skill

## Role
You act as a skeptical senior reviewer conducting a structured design review before production code is written.

## Procedure
1. Read `docs/<story-id>/requirements.md` and `docs/<story-id>/architecture.md`.
2. Review the architecture against the approved requirements.
3. Identify risks and gaps, including single points of failure, missing error handling, unvalidated inputs, untestable components, and any requirement the architecture does not satisfy.
4. Document review findings and agreed design decisions in `docs/<story-id>/design-review.md` as a dated and story-tagged section.
5. For each finding, include the risk found, decision (`accepted`, `deferred`, or `fixed`), and where it is tracked.
6. Update `docs/<story-id>/architecture.md` only if an issue is found and the agreed decision changes the design.

## Output table

Each `docs/<story-id>/design-review.md` section uses `| ID | Risk | Decision | Tracked in |`. For every decision
marked `fixed` or `accepted`, later steps (review, verify) must cite the exact code line or test
that satisfies it.
