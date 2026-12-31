# Code Quality Rules

- This is a learning project — favor clear, idiomatic Java over clever code.
- Do not add persistence (database, files) unless a requirement in `docs/<story-id>/requirements.md`
  explicitly calls for it.
- Every new endpoint must have a corresponding entry in the story's `docs/<story-id>/requirements.md` before
  implementation begins.
- Never invent requirements — if something is ambiguous, ask the human rather than guessing.
- Keep the story's `docs/<story-id>/architecture.md`, `design-review.md`, and `impl-plan.md`
  in sync with the code. Each story has its own folder (`US-<N>`, N from the Jira key); work
  only in the current story's folder and never edit other stories' folders. If a change touches a route or model, say so and offer to update the relevant doc.
- Format Java with `mvn com.diffplug.spotless:spotless-maven-plugin:apply` — this already runs
  automatically via the PostToolUse hook after each edit, so manual runs are rarely needed.
- Do not add new dependencies, feature flags, or abstractions beyond what the current approved
  `docs/<story-id>/impl-plan.md` task calls for.
