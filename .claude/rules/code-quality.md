# Code Quality Rules

- This is a learning project — favor clear, idiomatic Java over clever code.
- Do not add persistence (database, files) unless a requirement in `docs/requirements.md`
  explicitly calls for it.
- Every new endpoint must have a corresponding entry in `docs/requirements.md` before
  implementation begins.
- Never invent requirements — if something is ambiguous, ask the human rather than guessing.
- Keep `docs/architecture.md`, `docs/design-review.md`, and `docs/impl-plan.md` in sync with
  the code. If a change touches a route or model, say so and offer to update the relevant doc.
- Format Java with `mvn com.diffplug.spotless:spotless-maven-plugin:apply` — this already runs
  automatically via the PostToolUse hook after each edit, so manual runs are rarely needed.
- Do not add new dependencies, feature flags, or abstractions beyond what the current approved
  `docs/impl-plan.md` task calls for.
