# Bookshelf API — Claude Code Project Instructions

This repo is a Java 17 / Spring Boot prototype used for an Agentic SDLC
capstone exercise. Applies to every Claude Code session here.

## Build and test

- Run the app: `mvn spring-boot:run` (UI at `http://localhost:8080/`)
- All tests: `mvn test`
- Integration tests only: `mvn test -Dtest=BookControllerTest`
- Functional/UI tests only: `mvn test -Dtest=BookApiFunctionalTest` (opens a visible Chrome)
- Format Java: `mvn com.diffplug.spotless:spotless-maven-plugin:apply`
  (runs automatically through the PostToolUse hook after each edit)

## General rules

Detailed, enforceable rules live in `.claude/rules/` so this file stays short:

- [`code-quality.md`](.claude/rules/code-quality.md) — idiomatic Java, no unrequested
  persistence, requirements-before-implementation, keeping docs in sync.
- [`git.md`](.claude/rules/git.md) — branch naming, per-step commits, destructive-operation
  limits.
- [`secrets.md`](.claude/rules/secrets.md) — `.env` and MCP credential handling.
- [`approval-gates.md`](.claude/rules/approval-gates.md) — which steps need explicit human
  sign-off and what counts as approval.

## Agentic SDLC: subagents and skills

Run the full workflow by asking Claude to use the orchestrator-agent, e.g. "use the
orchestrator-agent for US-107" or "resume the orchestrator-agent". It runs in the main
conversation's orchestrator-agent invocation, which delegates each step to a subagent in
`.claude/agents/` and hands back to the main conversation for every human approval or
question. Each subagent preloads its role skill from `.claude/skills/`:

| Step                       | Subagent (`.claude/agents/`) | Skill (`.claude/skills/`) | Output                                |
| -------------------------- | ---------------------------- | ------------------------- | ------------------------------------- |
| Full workflow              | `orchestrator-agent`         | — (self-contained)        | status per step                       |
| 1. Requirements            | `requirements-agent`         | `requirements-skill`      | `docs/requirements.md`                |
| 2. Architecture            | `architect-agent`            | `architecture-skill`      | `docs/architecture.md`                |
| 3. Design Review           | `design-review-agent`        | `design-review-skill`     | `docs/design-review.md`               |
| 4. Implementation Planning | `planner-agent`              | `planner-skill`           | `docs/impl-plan.md`                   |
| 5. Implementation          | `implementation-agent`       | `implementation-skill`    | code, tests, `docs/implementation.md` |
| 6. Review                  | `code-review-agent`          | `code-review-skill`       | `docs/review.md`                      |
| 7. Verify                  | `verify-agent`               | `verify-skill`            | `docs/verify.md`                      |
| 8. PR Using Agentic SDLC   | `pr-agent`                   | `pr-skill`                | `docs/pr.md`, `CHANGELOG.md`, the PR  |

The story can come from a Jira key, a Confluence page, a `.docx` path, or inline text.
The orchestrator works on the branch already checked out when it is invoked, commits each
step's artifacts there, and stops for approval of the requirements, the implementation plan,
and the push/PR (see [`approval-gates.md`](.claude/rules/approval-gates.md)).

A single step can also be run directly, either by asking Claude to use the step's subagent
(e.g. "use the architect-agent for US-103") or via its `.claude/commands/` slash command:

| Step                       | Slash command               | Agent used             |
| -------------------------- | --------------------------- | ---------------------- |
| Full workflow              | `/sdlc-orchestrate`         | `orchestrator-agent`   |
| 1. Requirements            | `/sdlc-requirements`        | `requirements-agent`   |
| 2. Architecture            | `/sdlc-architecture`        | `architect-agent`      |
| 3. Design Review           | `/sdlc-design-review`       | `design-review-agent`  |
| 4. Implementation Planning | `/sdlc-implementation-plan` | `planner-agent`        |
| 5. Implementation          | `/sdlc-implement`           | `implementation-agent` |
| 6. Review                  | `/sdlc-code-review`         | `code-review-agent`    |
| 7. Verify                  | `/sdlc-verify`              | `verify-agent`         |
| 8. PR Using Agentic SDLC   | `/sdlc-pr`                  | `pr-agent`             |

Each command takes the story key/slug as its argument, e.g. `/sdlc-requirements US-107`.
Bypassing the orchestrator this way does not bypass the approval gates above.

## Hooks and MCP

- `.claude/settings.json` registers the hooks in `.claude/hooks/`:
  - PreToolUse (`pre-tool-use.js`) blocks destructive shell commands and secret leakage
    (see [`git.md`](.claude/rules/git.md) for the exact destructive-operation limits).
  - PostToolUse (`post-tool-use.js`) formats edited files.
- `.mcp.json` defines the `mcp-atlassian` (Jira) and `github` MCP servers — see
  [`secrets.md`](.claude/rules/secrets.md) for how their credentials are handled.
