# Bookshelf API — Claude Code Project Instructions

This repo is a Java 17 / Spring Boot prototype used for an Agentic SDLC
capstone exercise. Applies to every Claude Code session here.

## Build and test

- Run the app: `mvn spring-boot:run` (UI at `http://localhost:8080/`)
- All tests: `mvn test`
- Integration tests only: `mvn test -Dtest=BookControllerTest`
- Functional/UI tests only: `mvn test -Dtest=BookApiFunctionalTest` (opens a visible Chrome)
- Format Java: `mvn com.diffplug.spotless:spotless-maven-plugin:apply`
  (runs automatically through the PostToolUse hook after each edit; the hook also runs a pinned
  Prettier on `.js/.html/.css/.md/.json`)
- Dependency audit (OSV): `python .claude/skills/code-review-skill/scripts/osv_audit.py`
  (exit 0 = clean, 1 = vulnerable, 2 = audit could not run)
- Hook and script tests: `node --test ".claude/hooks/*.test.js"` (use the glob; a bare directory fails on
  Node 22)
- Prerequisites: JDK 17, Maven, **Node.js** (both hooks run on `node`; without it they do not run),
  Python 3 (audit script, `.docx` extraction), `gh` CLI, `uvx` (MCP server).
- CI: `.github/workflows/build-and-test.yml` (Spotless check + `mvn test` under Xvfb) and
  `claude-tooling.yml` (hook tests, audit script syntax).

## General rules

Detailed, enforceable rules live in `.claude/rules/` so this file stays short:

- [`code-quality.md`](.claude/rules/code-quality.md) — idiomatic Java, no unrequested
  persistence, requirements-before-implementation, keeping docs in sync.
- [`git.md`](.claude/rules/git.md) — branch naming, single final commit, destructive-operation
  limits.
- [`secrets.md`](.claude/rules/secrets.md) — `.env` and MCP credential handling.
- [`approval-gates.md`](.claude/rules/approval-gates.md) — which steps need explicit human
  sign-off and what counts as approval.

## Agentic SDLC: subagents and skills

Run the full workflow by asking Claude to use the orchestrator-agent, e.g. "use the
orchestrator-agent for US-107" or "resume the orchestrator-agent". The orchestrator-agent is
itself a subagent (nested spawning and `SendMessage` resume were smoke-tested on 2026-12-31). It
delegates each step to a subagent in `.claude/agents/` and hands back to the main conversation for every human approval or
question. Each subagent preloads its role skill from `.claude/skills/`:

| Step                       | Subagent (`.claude/agents/`) | Skill (`.claude/skills/`) | Output                                           |
| -------------------------- | ---------------------------- | ------------------------- | ------------------------------------------------ |
| Full workflow              | `orchestrator-agent`         | — (self-contained)        | status per step                                  |
| 1. Requirements            | `requirements-agent`         | `requirements-skill`      | `docs/<story-id>/requirements.md`                |
| 2. Architecture            | `architect-agent`            | `architecture-skill`      | `docs/<story-id>/architecture.md`                |
| 3. Design Review           | `design-review-agent`        | `design-review-skill`     | `docs/<story-id>/design-review.md`               |
| 4. Implementation Planning | `planner-agent`              | `planner-skill`           | `docs/<story-id>/impl-plan.md`                   |
| 5. Implementation          | `implementation-agent`       | `implementation-skill`    | code, tests, `docs/<story-id>/implementation.md` |
| 6. Review                  | `code-review-agent`          | `code-review-skill`       | `docs/<story-id>/review.md`                      |
| 7. Verify                  | `verify-agent`               | `verify-skill`            | `docs/<story-id>/verify.md`                      |
| 8. PR Using Agentic SDLC   | `pr-agent`                   | `pr-skill`                | `docs/<story-id>/pr.md`, `CHANGELOG.md`, the PR  |

The story can come from a Jira key, a Confluence page, a `.docx` path, or inline text.
The orchestrator works on the branch already checked out when it is invoked and stops for
the human's answers to the requirements questions, approval of the implementation plan, and
confirmation of the push/PR (nothing is recorded in a file; see
[`approval-gates.md`](.claude/rules/approval-gates.md)).

Each story gets its own folder `docs/<story-id>/`, where `<story-id>` is `US-<N>` and N is the
numeric part of the Jira key (SCRUM-10 -> `US-10`; always the same number). All step outputs
go there. If the folder already exists the orchestrator asks whether to
resume or rerun. Story folders are committed with the code. There
are no per-step commits: one final commit (code, tests, `CHANGELOG.md`, story docs) is
made right before `git push`.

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
- `.claude/settings.json` also sets permissions: `git push` and `gh pr create` always ask the
  human, `gh pr merge` and `.env` reads are denied.
- `.mcp.json` defines only `mcp-atlassian` (Jira and Confluence, pinned version). GitHub work
  uses the `gh` CLI. See [`secrets.md`](.claude/rules/secrets.md) for how their credentials are handled.
  `requirements-agent` reads stories through the claude.ai Atlassian (Rovo) connector first and
  falls back to `mcp-atlassian`.
