# Bookshelf API — Agentic SDLC Capstone

A minimal Java/Spring Boot prototype (US-101: add + view books) set up as
the starting point for the capstone's 8-step Agentic SDLC exercise.

Books are stored in a local file-based H2 database under `data/` and remain
available after the application restarts.

Open `http://localhost:8080/` in a browser to use the bookshelf UI. It lists
saved books and provides a form for calling the `POST /books` API.

## Run it

```bash
mvn spring-boot:run
```

Then, in another terminal:

```bash
curl -X POST localhost:8080/books -H "Content-Type: application/json" \
  -d '{"title":"Dune","author":"Frank Herbert"}'

curl localhost:8080/books
```

## Run the tests

```bash
# All tests (unit + integration + functional/UI)
mvn test

# Integration tests only (BookControllerTest, MockMvc)
mvn test -Dtest=BookControllerTest

# Functional/automation tests only (BookApiFunctionalTest, REST Assured + Selenium, TestNG)
mvn test -Dtest=BookApiFunctionalTest
```

## What's already here

- `src/` — the Spring Boot implementation (US-101 add/view, US-102 filter/update/delete with
  validation, US-106 database-level uniqueness)
- `docs/<story-id>/` — one folder per story (e.g. `docs/US-10/`) with the SDLC artifacts
  produced by each step (requirements, architecture, design review, implementation plan,
  implementation, review, verify, PR). Committed with the code.
- `CLAUDE.md` — project rules loaded into every Claude Code session
- `.claude/agents/` — the eight role subagents (requirements, architect,
  design review, planner, implementation, code review, verify, PR) plus
  `orchestrator-agent`, which runs the whole workflow
- `.claude/skills/` — the detailed role instructions each of the eight role
  subagents preloads
- `.claude/hooks/` + `.claude/settings.json` — a PreToolUse safety gate
  (blocks destructive commands and secret leakage) and a PostToolUse
  formatter (Spotless for Java, Prettier for web/docs files)
- `.mcp.json` — Jira/Confluence (`mcp-atlassian`, pinned version); set
  `JIRA_URL`, `JIRA_USERNAME`, `JIRA_API_TOKEN`, `CONFLUENCE_URL`,
  `CONFLUENCE_USERNAME`, and `CONFLUENCE_API_TOKEN` in your environment before starting
  Claude Code. GitHub access uses the `gh` CLI, not an MCP server.
- Node.js is required: both hooks run on `node` (`node --test ".claude/hooks/*.test.js"` runs their tests)

## Next steps

1. Bring in a real requirement change (e.g. "add a read/unread status and
   let users filter by it") and run it through all 8 steps:
   requirements → architecture → design review → planning → implementation
   → code review → verify → PR.
2. Run the whole workflow from Claude Code by asking for the orchestrator agent:
   ```
   use the orchestrator-agent for US-103: add a read/unread status and let users filter by it
   ```
   It stops for your answers to the requirements questions, for approval of the
   implementation plan, and for confirmation before the push/PR.
3. To run a single step instead, ask for its subagent, e.g.
   `use the architect-agent for US-103`.
