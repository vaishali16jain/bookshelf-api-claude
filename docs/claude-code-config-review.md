# Full Repository Review — Bookshelf API (Claude Code setup, application code, SDLC output)

- **Review date:** 2026-12-31
- **Branch reviewed:** `us-106-unique-book-constraint` @ `36c49b2` (plus uncommitted edit to
  `.claude/rules/git.md`). This is the head of open PR #2 → `main`.
- **Scope: everything in the repository**
  - **Part 1 — Claude Code setup** (F-xx): `CLAUDE.md`, `.claude/rules/*`, `.claude/agents/*`,
    `.claude/skills/*` (incl. `osv_audit.py`), `.claude/commands/*`, `.claude/hooks/*`,
    `.claude/settings*.json`, `.mcp.json`, `.gitignore`, `.github/workflows/*`, session handling.
  - **Part 2 — Application code and tests** (A-xx): `src/main/**` (Java, `application.properties`,
    static UI), `src/test/**`, `pom.xml`, `.vscode/settings.json`.
  - **Part 3 — SDLC output and delivery** (D-xx): `docs/*.md`, `CHANGELOG.md`, `README.md`, PR #2.
- **What was actually run** (not taken from the docs): full `mvn test` once, the functional test
  class twice more, `osv_audit.py`, OSV advisory lookups, `gh pr view 2`, and the hook regex port.
  See Appendix C.
- **How to use this file:** each finding has an ID, a severity, evidence, and a concrete fix. Work
  through the [Remediation checklist](#remediation-checklist) at the end and tick items off as they
  are fixed. Re-run the [hook test matrix](#appendix-a--pretooluse-hook-test-matrix) after changing the hooks.

Severity scale: **Critical** = a safety control is not working at all · **High** = a gap that can
break a rule or the workflow · **Medium** = something wrong or fragile that should be fixed ·
**Low** = polish, consistency, or cost.

---

## 0. Remediation status (updated 2026-12-31, after the review)

Working-tree changes only; **nothing is committed or pushed**.

| Item                 | Status                                              | What was done / evidence                                                                                                                                                                                                                                                                                                                                                            |
| -------------------- | --------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| A-05                 | **Fixed**                                           | `tomcat.version` → 11.0.29, `httpclient5.version` → 5.6.4. `osv_audit.py`: 180 coordinates, 0 vulnerable, exit 0                                                                                                                                                                                                                                                                    |
| A-06                 | **Fixed**                                           | Removed unused `dotenv-java` from `pom.xml`                                                                                                                                                                                                                                                                                                                                         |
| A-01                 | **Fixed**                                           | Root cause measured (hidden Chrome page → animations never run). Test disables CSS animations. Full suite passed 2 of 2 runs after 3 of 3 failures before                                                                                                                                                                                                                           |
| A-02                 | **Fixed**                                           | New `BookConstraintRejectionTest` (pre-check stubbed to miss, real H2, asserts `400 "record already exist"` and one row); `BookConcurrencyTest` Javadoc corrected                                                                                                                                                                                                                   |
| A-04                 | **Partly fixed**                                    | Handler now logs the underlying exception. Constraint naming/matching **not done**: renaming the constraint under `ddl-auto=update` could add a second unique index to the live `./data` DB. Needs a decision                                                                                                                                                                       |
| D-01 / D-02          | **Partly fixed**                                    | `CHANGELOG.md` corrected. `docs/pr.md`, `docs/verify.md`, `docs/review.md` still carry the old claims (they are dated SDLC records; fix by rerunning Steps 6-8)                                                                                                                                                                                                                     |
| Full suite           | **Pass**                                            | 46 JUnit + 7 TestNG = 53 tests, 0 failures, `BUILD SUCCESS` (twice); `spotless:check` passes                                                                                                                                                                                                                                                                                        |
| F-02                 | **Fixed**                                           | `settings.json`: `ask` for `git push` / `gh pr create`, `deny` for `gh pr merge` and nested `.env` reads (Bash and PowerShell forms). JSON validated; the permission rules have **not** been exercised in a live session                                                                                                                                                            |
| F-08                 | **Fixed**                                           | `Edit` added to `code-review-agent` tools; skill says to append, never rewrite                                                                                                                                                                                                                                                                                                      |
| F-09                 | **Fixed**                                           | `osv_audit.py` maps any unexpected exception to exit 2; `py_compile` passes and the earlier run exits 0                                                                                                                                                                                                                                                                             |
| F-13                 | **Fixed**                                           | `code-review-skill`, `verify-skill`, and the orchestrator now treat any `fail` as `Status: blocked`                                                                                                                                                                                                                                                                                 |
| F-15                 | **Fixed**                                           | Dropped the unreadable `checklist.xlsx` precedence clause; embedded table is the source of truth                                                                                                                                                                                                                                                                                    |
| F-16                 | **Fixed**                                           | Orchestrator passes the base branch to subagents                                                                                                                                                                                                                                                                                                                                    |
| F-22                 | **New, open**                                       | `orchestrator-agent.md` is git-ignored by your global ignore and was never committed (see F-22)                                                                                                                                                                                                                                                                                     |
| **Blocked on you**   | A-03 / D-05                                         | Needs a requirement decision: PUT duplicates, whitespace trimming, legacy rows                                                                                                                                                                                                                                                                                                      |
| **Blocked on you**   | D-03                                                | Splitting PR #2 needs a force-push; needs your explicit OK                                                                                                                                                                                                                                                                                                                          |
| F-01                 | **Fixed and observed**                              | Node v26.15.1 installed. PreToolUse command is now `node … \|\| exit 2` (fails closed). Observed live: in this session, whose PATH predates the Node install, the hook blocked a harmless shell command with `node: command not found` instead of allowing it. **Restart VS Code / Claude Code** so the session picks up Node                                                       |
| F-03 / F-06          | **Fixed**                                           | `pre-tool-use.js` rewritten (logic exported as `evaluate()`). Original 32-case matrix against the real hook: **30 OK, 0 GAP** (the other 2 are push/PR, gated by `permissions.ask`). New `pre-tool-use.test.js`: 82 tests, all pass, including normal commands that must stay allowed                                                                                               |
| F-12                 | **Fixed**                                           | `post-tool-use.js` rejects paths outside the project or with unsafe characters; Java formatter failure exits 2. Exercised: clean Java 0, markdown 0, outside-project 0, unsafe path 0, Java syntax error 2                                                                                                                                                                          |
| F-11                 | **Partly fixed**                                    | Prettier pinned to 3.10.3. MCP servers (`uvx mcp-atlassian`, `npx -y …server-github`) still unpinned; waiting on the F-07/F-10 decision                                                                                                                                                                                                                                             |
| F-14                 | **Fixed**                                           | Direct `sdlc-*` commands now say when to commit, require visible approval for the previous gate, and block on `fail`                                                                                                                                                                                                                                                                |
| F-17                 | **Fixed**                                           | CLAUDE.md, `secrets.md`, README updated (Node prerequisite, Confluence vars, permissions, CI, stale US-101 wording). They still describe the `github` and `jira` MCP entries as they exist today                                                                                                                                                                                    |
| F-19                 | **Fixed**                                           | New `.github/workflows/claude-tooling.yml` runs `node --test ".claude/hooks/*.test.js"`, `py_compile` on the audit script, and JSON validity. **First GitHub run failed**: `node --test .claude/hooks/` (bare directory) worked on Node 26 locally but fails on the workflow's Node 22 with `Cannot find module`; reproduced locally with `npx node@22` and fixed by using the glob |
| F-20                 | **Fixed**                                           | Removed the false `CHANGELOG.md` deliverable from 7 agents; `pr-agent` input wording corrected                                                                                                                                                                                                                                                                                      |
| F-21                 | **Partly fixed**                                    | `$schema` added to `settings.json`. `model:` and `argument-hint:` not changed (optional)                                                                                                                                                                                                                                                                                            |
| F-22                 | **Fixed**                                           | `.gitignore` now un-ignores `.claude/agents/*`; `git status` shows `orchestrator-agent.md` as untracked. Committed in `e7299c0`. The global ignore also hid `.claude/skills/*` and `.claude/scripts/*`, so those are un-ignored too                                                                                                                                                 |
| **Needs a decision** | F-04, F-05, F-07, F-10                              | Orchestrator nesting smoke test, approval-record design, removing the `jira` / `github` MCP entries                                                                                                                                                                                                                                                                                 |
| Not started          | A-07..A-10, D-04, D-06 (rerun-note placement), F-18 | Low-priority code/UI/test-infra items need requirement decisions or are cosmetic; F-18 (the `git.md` edit) is now committed                                                                                                                                                                                                                                                         |

### Update 2026-12-31 (after PR #3 and PR #4)

PR #2 and #3 are merged; PR #4 holds the rest (working-tree changes after it are uncommitted).
The per-row table above is the earlier snapshot. Current state of every item:

| Item | Status |
| ---- | ------ |
| F-04, F-05, F-07, F-10, F-11 | **Fixed in PR #4**: nested orchestrator smoke-tested, `docs/approvals.md` added, `jira`/`github` MCP entries removed, `mcp-atlassian` pinned |
| A-03, A-04, A-08 (trim), D-05 | **Fixed in PR #4** (US-106.1): PUT duplicates allowed by decision, trimming, startup backfill, named constraint matched in the handler |
| D-03 | **Resolved**: PRs #2 and #3 merged |
| A-07 | **Fixed**: pre-check now queries the normalized columns via `Book.normalize()`, the same function that fills them |
| A-09 | **Fixed**: API status reflects `/books` success/failure, API error message shown, `textContent` instead of `innerHTML` |
| A-10 | **Partly fixed**: unique in-memory DB name per context, wildcard import removed, `.vscode/` untracked and ignored. **Not changed**: visible Chrome (deliberate, commit `925f55b`, documented in CLAUDE.md) and `webdrivermanager` |
| D-01 / D-02 | **Fixed** by dated correction sections in `docs/pr.md`, `docs/verify.md`, `docs/review.md` (history left as written); skills now require citing the code line for each design decision and the environment for each test count |
| D-06 | **Fixed**: `docs/pr.md` rerun note moved to the end, stale `trace.db` deleted, README already current, one-line rule for no-change reruns added to the review/verify skills |
| F-21 | **Fixed** except per-agent `model:` (a cost vs quality choice, left unset): `argument-hint` on all commands, design-review output table |
| A-08 (DTO, transactions) | **Open by decision**: recorded limitations, not changed |
| F-02 | **Still unverified live**: `ask`/`deny` permission rules |
| Live `./data` DB | **Still unchecked**: legacy-row count and constraint state |

Local `mvn test` after these changes: 53 JUnit + 7 TestNG = 60, 0 failures, `BUILD SUCCESS`.

---

## 1. Scorecard

| Area                          | Verdict                    | Key issue                                                                                |
| ----------------------------- | -------------------------- | ---------------------------------------------------------------------------------------- |
| CLAUDE.md                     | Good, with doc drift       | MCP and formatting sections don't match `.mcp.json` / the hooks (F-17)                   |
| Rules (`.claude/rules/`)      | Good structure             | Rules are enforced by instructions only; `git.md` edit not committed (F-18)              |
| Agents (`.claude/agents/`)    | Good, consistent hand-back | Orchestrator relies on nested subagents (F-04); code-review agent has no Edit (F-08)     |
| Skills (`.claude/skills/`)    | Good                       | `checklist.xlsx` can't be read (F-15); audit script exit-code clash (F-09)               |
| Slash commands                | Adequate                   | Direct mode skips per-step commits and approval checks (F-14)                            |
| Hooks                         | **Not running**            | Node.js not installed, so both hooks fail open (F-01); pattern gaps (F-03)               |
| Settings / permissions        | Partial                    | No permission gate on `git push` / `gh pr create` (F-02)                                 |
| MCP (`.mcp.json`)             | Broken / stale             | `jira` entry invalid (F-07); `github` server deprecated and unused (F-10)                |
| Session management / resume   | Weak                       | Approvals exist only in the conversation, so a new session can't see them (F-05)         |
| CI                            | Good for Java              | `.claude/**` (hooks) is never tested (F-19)                                              |
| Application code (`src/main`) | Clean, small, readable     | PUT can create duplicates (A-03); every integrity error reported as a duplicate (A-04)   |
| Tests (`src/test`)            | Broad coverage             | **UI test fails 3/3 locally** (A-01); concurrency test doesn't force the race (A-02)     |
| Dependencies (`pom.xml`)      | **Fail**                   | 2 CRITICAL advisories incl. production Tomcat (A-05); unused `dotenv-java` (A-06)        |
| SDLC docs / CHANGELOG         | Thorough but overstated    | Claim 52/52 passing and a "forced" race, neither true (D-01, D-02)                       |
| PR #2 / delivery              | **Not reviewable as is**   | 37 commits / 74 files incl. all of US-102 + tooling, but described as US-106 only (D-03) |

### What is done well

- Clear role separation: 8 step agents, each preloading exactly one role skill via `skills:` frontmatter.
- All 9 agents share the same hand-back contract (`## Awaiting human` / `Status: complete|blocked|failed`).
- Detailed rules live in `.claude/rules/`, which keeps `CLAUDE.md` short (Claude Code loads them automatically).
- `.env` is gitignored, not tracked (`git ls-files` confirms), and listed in `permissions.deny`.
  `settings.local.json` is gitignored.
- The `rm -rf` allowlist in `pre-tool-use.js` correctly handles chained commands (`rm -rf target src` is blocked).
- Git history shows the per-step commit rule followed (`US-106 step 1` … `step 8`, plus reruns).
- `osv_audit.py` gives the Dependency Safety check real, repeatable evidence.
- CI runs the Spotless check and the full test suite, including Selenium under Xvfb.

---

## 2a. Part 1 — Claude Code setup findings

### F-01 · Critical · Hooks never run: Node.js is not installed

- **Files:** `.claude/settings.json:12`, `.claude/settings.json:24`
- **Evidence:** both hooks run `node "${CLAUDE_PROJECT_DIR}/.claude/hooks/…js"`. On this machine:
  - `node` → `command not found` (exit 127) in Git Bash.
  - `Get-Command node` / `Get-Command npx` → nothing found in PowerShell.
  - No `node.exe` under `Program Files\nodejs`, `%LOCALAPPDATA%\Programs\nodejs`, nvm, or VS Code folders.
- **Impact:** if a hook command exits with anything other than 2, Claude Code treats it as a
  non-blocking error and **the tool call still runs**. So:
  - the PreToolUse safety gate (destructive commands, secret leaks) is **off**;
  - the PostToolUse formatter (Spotless / Prettier) never runs, so the claim in CLAUDE.md, the
    rules, and `implementation-skill` that files are formatted after each edit is false; and
  - the `github` MCP server (`npx`) can't start for the same reason. It failed with
    `CONNECTION_CLOSED` in this session.
- **Fix:**
  1. Install Node.js LTS so `node` and `npx` are on the PATH, then restart VS Code / Claude Code.
  2. Make the safety hook **fail closed** so a missing runtime blocks instead of allowing:
     `"command": "node \"${CLAUDE_PROJECT_DIR}/.claude/hooks/pre-tool-use.js\" || exit 2"`.
  3. Optional: add a `SessionStart` hook that warns when `node` / `mvn` are missing.
  4. After the fix, run the hook test matrix (Appendix A) with real `node`.

### F-02 · High · The push/PR approval gate is enforced only by instructions

- **Files:** `.claude/settings.json:2-4`, `.claude/rules/approval-gates.md:8`, `.claude/skills/pr-skill/SKILL.md:18-19`
- **Evidence:** nothing technical stops `git push` or `gh pr create`. The hook port allowed both
  (Appendix A, rows `NO-GATE`). The only `permissions` entry is the `.env` deny. Nothing stops
  `gh pr merge` either, even though "agents never merge" is a rule.
- **Impact:** an agent that misreads "ok" or "looks good" as approval can publish code. The rules
  explicitly say these words are not approval, but nothing enforces that.
- **Fix:** add permission rules so the human is always asked, in every permission mode:
  ```json
  "permissions": {
    "ask":  ["Bash(git push:*)", "Bash(gh pr create:*)", "PowerShell(git push:*)", "PowerShell(gh pr create:*)"],
    "deny": ["Read(./.env)", "Read(./.env.*)", "Read(**/.env)", "Read(**/.env.*)",
             "Bash(gh pr merge:*)", "PowerShell(gh pr merge:*)"]
  }
  ```
  (Check the exact `PowerShell(...)` rule syntax against your Claude Code version.)

### F-03 · High · The destructive-command patterns are easy to get around

- **File:** `.claude/hooks/pre-tool-use.js:6-15`
- **Evidence** (Appendix A, Python port of the hook's own regexes):
  - Not blocked: `rm -fr`, `rm -r -f`, `rm --recursive --force`, `git push -f`,
    `git push origin +main`, `Remove-Item -Force -Recurse` (flag order matters to the regex).
  - Also not blocked: `git clean -fdx`, `git checkout -- .`, `git restore .`, `git branch -D`,
    `git stash drop/clear`. `git.md` says to "never … discard uncommitted work" without checking first.
  - False positives: commit messages or greps that merely mention `--no-verify` or `drop table` are blocked.
- **Fix:** match the flags in any order and add the missing commands, for example:
  - `/\brm\s+(?=[^|;&\n]*-\w*r)(?=[^|;&\n]*-\w*f)/i` plus `--recursive` / `--force` variants
  - `/git\s+push\b[^|;&\n]*(\s-f\b|--force|\s\+\S)/i`
  - `/git\s+clean\s+-\w*f/i`, `/git\s+(checkout|restore)\s+(--\s+)?\.(\s|$)/i`, `/git\s+branch\s+-D\b/i`, `/git\s+stash\s+(drop|clear)/i`
  - `/Remove-Item\b(?=.*-Recurse)(?=.*-Force)/i`
  - Before matching `--no-verify` / `drop table`, remove quoted strings from the command.
  - Apply the `rm` allowlist logic to the new `rm` patterns too.

### F-04 · High · The orchestrator depends on nested subagents and SendMessage resume (needs verification)

- **Files:** `.claude/agents/orchestrator-agent.md:4,16-24,44-47`, `CLAUDE.md` ("It runs in the main conversation's orchestrator-agent invocation…")
- **Evidence:** the orchestrator is itself a subagent, and it (a) spawns step subagents with the
  `Agent` tool, and (b) expects to resume both itself and those step subagents with `SendMessage`
  after it hands back to the main conversation. Claude Code has historically **not** let subagents
  spawn subagents. Commit `36c49b2` removed the main-conversation `orchestrator-skill`, so there is
  no fallback left.
- **Impact:** if nesting isn't supported in your Claude Code version, the orchestrator either fails
  or does the specialist work itself. Doing the work itself violates its own rule: "Do not perform
  a specialist subagent's work yourself."
- **Fix:**
  1. Smoke test: ask for "use the orchestrator-agent for US-999 (inline: 'add a health endpoint')".
     Confirm in the transcript that `requirements-agent` runs as a **separate** subagent, and that
     after you answer the `## Awaiting human` questions, the orchestrator continues instead of starting over.
  2. If it doesn't work, bring back a main-conversation driver (a `/sdlc-orchestrate` command body
     or a skill holding the procedure) that calls the step agents directly.
  3. Fix the CLAUDE.md sentence to describe the mechanism you confirmed.

### F-05 · High · Session management: approvals aren't saved, so a resume can't trust them

- **Files:** `.claude/agents/orchestrator-agent.md:42-43,68-71`, `.claude/rules/approval-gates.md`
- **Evidence:** the orchestrator must "never infer completion from a file's existence alone", and
  completion requires approvals "recorded in the conversation". There is no durable approval
  record. US-102 approvals were written into `docs/impl-plan.md` by hand ("Approval gate
  (satisfied 2026-10-08)"), but US-106 has none. Commit messages carry no approval trailer. There
  is no `SessionStart` hook or state file.
- **Impact:** resuming via `SendMessage` works only inside the same session. After a restart,
  `/clear`, or context compaction, "resume" can either re-ask for every gate, or quietly assume
  approval from the files that exist.
- **Fix:**
  - At each gate, have the orchestrator (or the step agent in direct mode) record the approval
    durably. Either append to `docs/approvals.md`
    (`| US-106 | Gate 1 requirements | approved | 2026-12-28 | quoted approval text |`) or put a
    trailer such as `Approved-gate: requirements` in that step's commit.
  - Change the resume rule to "a step counts as complete when its commit exists and, for gated
    steps, its approval record exists".
  - Optional: add a `SessionStart` hook that prints the branch, the last `US-xxx step N` commit,
    and the next pending gate.

### F-06 · High · Secret-leak patterns miss common readers and environment dumps

- **Files:** `.claude/hooks/pre-tool-use.js:17-28`, `.claude/settings.json:3`
- **Evidence** (Appendix A): not blocked: `grep … .env`, `sed … .env`, `Select-String -Path .env`,
  `python -c "open('.env')"`, `cp .env x`, and full environment dumps `env`, `printenv`
  (no argument), `Get-ChildItem env:`. A dump prints `JIRA_API_TOKEN` and
  `GITHUB_PERSONAL_ACCESS_TOKEN`.
- **Fix:**
  - Block any command that names `.env` or `.env.*` as a whole word, except `.env.example`:
    `/(^|[\s'"/\\=])\.env(\.(?!example\b)[\w-]+)?(?=$|[\s'"|;&)])/im`.
  - Block bare environment dumps: `/(^|[;&|]\s*)(env|printenv|set)\s*($|[;&|])/i` and
    `/\b(Get-ChildItem|gci|dir|ls)\s+env:/i`.
  - Add `Read(**/.env)` and `Read(**/.env.*)` to the deny list to cover nested files.

### F-07 · Medium · `.mcp.json` `jira` entry is invalid and undocumented

- **File:** `.mcp.json:29-32`
- **Evidence:** `"type": "http", "url": "https://epam-testing.atlassian.net/jira"` is the Jira web
  UI, not an MCP endpoint. In this session it failed with `CONNECT_TIMEOUT`. It isn't in
  `enabledMcpjsonServers`, CLAUDE.md, or `secrets.md`, and no agent uses it. `requirements-agent`
  uses the Rovo connector and falls back to `mcp-atlassian`.
- **Fix:** remove the entry. If an HTTP Atlassian server is wanted, use the official remote MCP
  endpoint and document it.

### F-08 · Medium · `code-review-agent` has no `Edit` tool but must append to a 400-line file

- **Files:** `.claude/agents/code-review-agent.md:4`, `.claude/skills/code-review-skill/SKILL.md:22`
- **Evidence:** the tools are `Read, Write, Grep, Glob, Bash, PowerShell`. The skill says to add a
  "dated, story-tagged section" to `docs/review.md` (405 lines, 5 earlier sections). With only
  `Write`, the agent must regenerate the whole file to append a section.
- **Impact:** it can drop or garble earlier review history, or fall back to shell redirection,
  which goes around the formatter.
- **Fix:** add `Edit` to the tool list, and add to the skill: "append with Edit; never rewrite
  earlier sections".

### F-09 · Medium · `osv_audit.py` exit code 1 means two things

- **File:** `.claude/skills/code-review-skill/scripts/osv_audit.py:6,53-54,64-68`
- **Evidence:** the script defines `1 = vulnerabilities found`, but only catches `OSError`. A bad
  JSON response, a missing `results` key, or a decode error raises an uncaught exception, and
  Python then exits with **1**. Verified: an uncaught exception gave exit code 1. The skill maps
  exit 1 to "fail" and exit 2 to "needs-human-confirmation".
- **Fix:** wrap `main()` in `try/except Exception` that prints the error and calls `sys.exit(2)`.
  Also catch `ValueError` / `KeyError` around `query_osv`.

### F-10 · Medium · The `github` MCP server is deprecated, unpinned, and unused

- **Files:** `.mcp.json:18-28`, `.claude/settings.local.json:7`, `CLAUDE.md` (Hooks and MCP), `.claude/rules/secrets.md:5-8`
- **Evidence:** `@modelcontextprotocol/server-github` is the archived reference server, run with
  `npx -y` and no version. `grep mcp__github` over `.claude/` and CLAUDE.md finds nothing.
  `pr-skill` uses the `gh` CLI. It failed to connect this session (see F-01).
- **Fix:** remove it, together with its mention in CLAUDE.md and secrets.md and the
  `GITHUB_PERSONAL_ACCESS_TOKEN` requirement. If MCP access to GitHub is really needed, switch to
  the official `github/github-mcp-server` with a pinned version.

### F-11 · Medium · Unpinned tools are downloaded on every run

- **Files:** `.claude/hooks/post-tool-use.js:56`, `.mcp.json:5-8,20-24`
- **Evidence:** `npx --yes prettier` runs after every md/json/js/html/css edit, and
  `uvx mcp-atlassian` / `npx -y @modelcontextprotocol/server-github` start the MCP servers. None
  of them has a pinned version.
- **Impact:** supply-chain exposure, network access on every edit, and formatting that can change
  between runs.
- **Fix:** pin versions (`npx --yes prettier@3.x.y`, `uvx mcp-atlassian==x.y.z`), or add a
  `package.json` devDependency and call `npx --no-install prettier`.

### F-12 · Medium · PostToolUse formatter failures are hidden from Claude, and file paths aren't escaped

- **File:** `.claude/hooks/post-tool-use.js:12-17,46-56,62`
- **Evidence:** the hook writes errors to stderr but always exits 0, and for PostToolUse, Claude
  only sees stderr on exit 2. `filePath` is put directly into a shell command string
  (`shell: true`), so a path containing `"` or `$(...)` could break out of the quoting. The risk is low.
- **Fix:** exit 2 with a short message when the formatter fails, so Claude can fix the syntax.
  Use `spawnSync(cmd, argsArray, { shell: false })` (`mvn.cmd` / `npx.cmd` on Windows) instead of
  building a shell string.

### F-13 · Medium · A review or verify `fail` doesn't stop the workflow

- **Files:** `.claude/agents/orchestrator-agent.md:54,63-64`, `.claude/skills/code-review-skill/SKILL.md:21`, `.claude/skills/verify-skill/SKILL.md:9-10`
- **Evidence:** the orchestrator stops only on `Status: blocked|failed`. Nothing tells
  `code-review-agent` or `verify-agent` which `Status:` to report when a checklist area is `fail`.
  A review with `fail` rows plus `Status: complete` would move on to Step 7 and then the PR.
- **Fix:** add to both agents: "If any checklist area or verification item is `fail`, end with
  `Status: blocked - <n> failing items`." Add to the orchestrator: "On a blocked review/verify,
  hand back with the rework proposal (rerun Step 5) and wait for approval."

### F-14 · Medium · Direct slash commands skip per-step commits and approval checks

- **Files:** `.claude/commands/sdlc-*.md`, `.claude/rules/git.md:6-8`
- **Evidence:** only the orchestrator commits step artifacts. `/sdlc-architecture`,
  `/sdlc-implement`, `/sdlc-verify` and the others say nothing about committing. `/sdlc-implement`
  says "Requires an approved `docs/impl-plan.md`" but gives no way to check that approval exists
  (see F-05).
- **Fix:** add one line to each step command: "After the agent reports `Status: complete` (and any
  gate is approved), commit its artifacts as `US-xxx step N: <name>`." In gated-prerequisite
  commands (`/sdlc-architecture`, `/sdlc-implement`), add: "Stop if there is no approval record for
  the previous gate."

### F-15 · Medium · The `checklist.xlsx` precedence instruction can't be carried out

- **File:** `.claude/skills/code-review-skill/SKILL.md:16,37`
- **Evidence:** the skill says to follow `checklist.xlsx` if it differs from the embedded table,
  but the `Read` tool can't parse `.xlsx` and no script extracts it.
- **Fix:** either drop the precedence clause and treat the embedded table as the source of truth,
  or add `scripts/dump_checklist.py`, a standard-library zip/XML reader like the one in
  `requirements-skill`, and tell the agent to run it.

### F-16 · Medium · Base branch is referenced but never supplied

- **Files:** `.claude/skills/code-review-skill/SKILL.md:15`, `.claude/skills/pr-skill/SKILL.md:19`, `.claude/agents/orchestrator-agent.md:39-41`
- **Evidence:** both skills use `<base>` "given by the orchestrator", but the orchestrator's
  procedure only passes the branch name and the story source.
- **Fix:** orchestrator procedure step 1: "Pass the branch name, base branch (default `main`), and
  story source to each subagent."

### F-17 · Medium · Documentation doesn't match the configuration

| Where                                     | Says                                                            | Reality                                                                                    |
| ----------------------------------------- | --------------------------------------------------------------- | ------------------------------------------------------------------------------------------ |
| `CLAUDE.md` Hooks and MCP                 | `.mcp.json` defines `mcp-atlassian` (Jira) and `github`         | Also defines a `jira` HTTP entry; `mcp-atlassian` also serves Confluence                   |
| `CLAUDE.md`, `.claude/rules/secrets.md`   | Jira comes through `mcp-atlassian`                              | `requirements-skill` uses the **claude.ai Atlassian Rovo** connector first                 |
| `.claude/rules/secrets.md:5-6`            | Lists `JIRA_*` and `GITHUB_PERSONAL_ACCESS_TOKEN`               | `.mcp.json` also uses `CONFLUENCE_URL/USERNAME/API_TOKEN`                                  |
| `CLAUDE.md` Build/test, `code-quality.md` | PostToolUse runs Spotless on Java                               | Also runs Prettier on `.md/.json/.js/.html/.css`, and currently runs nothing at all (F-01) |
| `CLAUDE.md`                               | "runs in the main conversation's orchestrator-agent invocation" | Unclear wording; see F-04                                                                  |
| `CLAUDE.md`                               | —                                                               | Doesn't mention `osv_audit.py`, `checklist.xlsx`, or the CI workflow                       |

**Fix:** update CLAUDE.md, `secrets.md`, and README together after F-07, F-10, and F-01 are settled.

### F-18 · Low · Uncommitted rule change

- **File:** `.claude/rules/git.md:4-5` (working tree)
- **Evidence:** `git status` shows ` M .claude/rules/git.md`. It adds "The orchestrator-agent works
  on whichever branch is already checked out…". This matches commit `36c49b2`, but the rule change
  isn't committed.
- **Fix:** commit it, e.g. `Rules: orchestrator stays on current branch`.

### F-19 · Low · CI doesn't test the Claude tooling

- **File:** `.github/workflows/build-and-test.yml:6-15`
- **Evidence:** the `paths:` filters cover only `src/**`, `pom.xml`, and the workflow itself.
  Changes to the hooks or `osv_audit.py` are never tested. Earlier hook regressions were fixed by
  hand (`f3d8c2d`, `505aed9`).
- **Fix:** turn Appendix A into `.claude/hooks/pre-tool-use.test.js` (`node --test`). Add a CI job
  triggered by `.claude/**` that runs it, plus `python -m py_compile` on the audit script.

### F-20 · Low · Copy-paste and wording problems in agents and commands

- Every step agent says "The `docs/` **and `CHANGELOG.md`** files named above are required
  deliverables". Only `pr-agent` produces `CHANGELOG.md` (e.g. `architect-agent.md:22`,
  `planner-agent.md:22`, `verify-agent.md:27`). Reword per agent.
- `requirements-agent.md:20`: the Bash restriction ("only for extracting text from a `.docx`") sits
  under **Output**. Move it to a "Tool use" section. It is advisory only, because the agent has
  unrestricted Bash.
- `pr-agent.md:12`: "Step 8 input: read `docs/verify.md`" should be "Step 7 output".
- `commands/sdlc-pr.md:7`: "Draft the PR description and `CHANGELOG.md` entry in `docs/pr.md`"
  reads as if the changelog goes into `docs/pr.md`.
- `orchestrator-agent.md:59-61`: the "git-only" shell limit is advisory, because the agent has full
  Bash/PowerShell. That's acceptable, but F-02's permission rules then matter more.

### F-22 · High · `orchestrator-agent.md` is not tracked by git (found during remediation)

- **File:** `.claude/agents/orchestrator-agent.md`
- **Evidence:** `git check-ignore -v` → matched by `C:\Users\vaishali_jain1/.config/git/ignore:21`
  (`.claude/agents/*`). `git ls-files .claude/agents` lists the other 8 agents but not the
  orchestrator. The file has never been committed, so PR #2 doesn't contain it, a fresh clone or CI
  doesn't have it, and `git status` never shows edits to it. The other 8 agents are tracked only
  because they were committed before that ignore rule existed or were force-added.
- **Impact:** the headline workflow in CLAUDE.md ("use the orchestrator-agent") doesn't work for
  anyone else who checks out the repo, and changes to the file are invisible to review.
- **Fix:** remove that line from the global ignore (or add `!.claude/agents/` to this repo's
  `.gitignore`), then `git add .claude/agents/orchestrator-agent.md`. Check the global ignore for
  other `.claude/` patterns that could hide further files.

### F-21 · Low · Cost and ergonomics

- No agent sets `model:`, so all inherit the session model. The doc-only steps (architect,
  design-review, planner, pr) could use a cheaper model. This is optional; first decide whether
  quality or cost matters more.
- Commands have no `argument-hint:` frontmatter (e.g. `argument-hint: <US-xxx | Jira key | .docx path | "resume">`).
- `settings.json` has no `"$schema": "https://json.schemastore.org/claude-code-settings.json"`,
  which would give editor validation.
- `design-review-skill` doesn't define an output table, unlike the other skills. Add
  `| ID | Risk | Decision | Tracked in |` for consistent `docs/design-review.md` sections.

---

## 2b. Part 2 — Application code, tests, and dependencies

### A-01 · High · `BookApiFunctionalTest` UI test fails consistently on this machine

- **File:** `src/test/java/com/example/bookshelf/automation/BookApiFunctionalTest.java:173-188`, `src/main/resources/static/styles.css:51,57`
- **Evidence:** `uiAddBookThroughFormUpdatesShelfAndCount` failed on **3 of 3** local runs (one full
  `mvn test`, two runs of `-Dtest=BookApiFunctionalTest`) with
  `java.lang.AssertionError: expected [Dune] but found []` at line 186. The other 51 tests passed.
  CI on PR #2 (Linux + Xvfb) reports success.
- **Cause (measured, 2026-12-31; my first guess of an animation _race_ was wrong):** a diagnostic
  run showed `document.hidden = true`, `visibilityState = "hidden"`, and the `.book` card at
  `opacity: 0` three seconds after the book was added. Chrome doesn't run CSS animations in a page
  it considers hidden (the test's visible window was behind other windows), so the card's 300 ms
  fade-in never finishes, and Selenium's `getText()` returns `""` for an `opacity: 0` element.
  CI passes because under Xvfb the page counts as visible. A side issue:
  `textToBePresentInElementLocated(…, "1")` is a _contains_ check (it would also match `"10"`).
- **Fix (applied):** the test now disables CSS animations after page load, waits with
  `textToBe(#book-count, "1")` and `visibilityOfElementLocated(.book-title)`, and keeps the visible
  Chrome window chosen in commit `925f55b`.

### A-02 · High · The concurrency test doesn't force the race it claims to prove

- **File:** `src/test/java/com/example/bookshelf/controller/BookConcurrencyTest.java:28-32,52-64`
- **Evidence:** design review 2026-12-28 finding #4 (`docs/architecture.md` "Concurrency acceptance
  test") requires that the test "force both threads past the pre-check before either reaches
  `save()`, e.g. with a `CyclicBarrier` that both threads await **immediately after the pre-check**".
  The implementation awaits the barrier **before** `mockMvc.perform(...)`, i.e. before the
  pre-check. Both requests start together, but one can finish its `save()` before the other runs
  `existsBy…`. In that case the second request is rejected by the pre-check, not the DB constraint,
  and the test still passes. The class Javadoc ("two threads that both pass the application-level
  pre-check before either calls save()") is therefore **not guaranteed**. In practice the race
  usually does happen: the H2 unique-index violation appears in the log of every run I observed,
  and the docs record 12 runs with the violation each time. So the gap is "not deterministic", not
  "never exercised".
- **Mitigation that exists:** `BookRepositoryTest` proves the constraint fires, and
  `GlobalExceptionHandlerTest` proves the mapping, but only as separate unit tests. **No test
  deterministically drives a DB-constraint rejection through HTTP to `400 "record already exist"`.**
  That is acceptance criterion (b) end to end.
- **Fix (deterministic, no timing):** in a `@SpringBootTest`, use
  `@MockitoSpyBean BookRepository` and stub `existsByTitleIgnoreCaseAndAuthorIgnoreCase` to return
  `false`. Seed a row, then `POST` the duplicate and assert `400` + `"record already exist"` and
  exactly one row. Keep the concurrency test, but correct its Javadoc. Alternatively, put the
  barrier inside a spied `existsBy…` answer, so both threads really are past the pre-check.

### A-03 · Medium · `PUT /books/{id}` can create a duplicate, and its duplicate behaviour is undocumented

- **Files:** `src/main/java/com/example/bookshelf/service/BookService.java:47-52`, `model/Book.java:25-29,54-59`
- **Evidence:** `updateAuthor` has no duplicate pre-check. Changing a book's author so that
  (title, author) collides with another book causes:
  1. **Normalized other row:** the DB constraint fires → `DataIntegrityViolationException` →
     `400 "record already exist"`. This behaviour isn't in US-102/US-106 requirements, isn't
     tested, and isn't in the architecture docs.
  2. **Legacy other row** (normalized columns `NULL`, written before US-106 — the design review
     accepted that such rows exist in `./data/bookshelf`): NULLs are distinct in the unique index,
     so the update **succeeds and creates a duplicate pair**. This is exactly what US-106 is meant
     to prevent.
- **Fix:** ask the human for the required PUT-duplicate contract (code-quality rule: don't invent
  requirements). Then add a pre-check in `updateAuthor` (`existsBy…` excluding the same id) plus
  tests. Backfill legacy rows once (e.g. a startup `UPDATE book SET normalized_title = LOWER(title)…
WHERE normalized_title IS NULL`, or simply re-save all rows) so the DB constraint covers every row.

### A-04 · Medium · Every `DataIntegrityViolationException` becomes "record already exist", and nothing is logged

- **File:** `src/main/java/com/example/bookshelf/exception/GlobalExceptionHandler.java:31-36`
- **Evidence:** the handler maps _any_ integrity violation (NOT NULL, length, FK, any future
  constraint) to the duplicate message and drops the exception without logging it. The
  architecture doc records this as an accepted risk ("Risk — blanket exception mapping"). There is
  also no catch-all handler, so other failures (415, 405, 500) return Spring's default error JSON
  rather than the `{"message": …}` contract.
- **Fix:** at minimum log the exception at WARN/DEBUG. Match the constraint name: give the
  constraint a name in `@UniqueConstraint(name = "uk_book_normalized_title_author", …)` and check
  `ex.getMostSpecificCause().getMessage()` for it. Otherwise, return a generic
  `400 "please check the request payload"` (or a 500).

### A-05 · High · Dependency Safety fails: 2 CRITICAL advisories, one in production Tomcat

- **File:** `pom.xml:24,29`
- **Evidence:** `python .claude/skills/code-review-skill/scripts/osv_audit.py` (run 2026-12-31) →
  exit 1:
  | Coordinate                                                                                 | Scope       | Advisory                                                 | OSV severity | Fixed in    |
  | ------------------------------------------------------------------------------------------ | ----------- | -------------------------------------------------------- | ------------ | ----------- |
  | `tomcat-embed-core:11.0.26`                                                                | **compile** | GHSA-hjgg-fgrg-v37h (RewriteValve rule processing)       | CRITICAL     | **11.0.29** |
  | `httpclient5:5.6.3`                                                                        | test        | GHSA-72q8-9rgw-5g6j (async client hostname verification) | CRITICAL     | **5.6.4**   |
  | Both versions are **explicitly pinned** in `pom.xml` properties, so they won't move until  |
  | someone edits them. Real-world exposure is probably low: the app doesn't configure a       |
  | RewriteValve, and httpclient5 is test-only. But `docs/review.md` / `docs/verify.md` record |
  | Dependency Safety as **Fail**, and the PR still went ahead as "non-blocking" (see D-04).   |
- **Fix:** set `<tomcat.version>11.0.29</tomcat.version>` (or later) and
  `<httpclient5.version>5.6.4</httpclient5.version>`, run `mvn test`, re-run the audit until it
  exits 0.

### A-06 · Medium · Unused `dotenv-java` dependency in compile scope

- **File:** `pom.xml:115-119`
- **Evidence:** `grep -ri dotenv src` finds nothing. It ships in the production artifact (compile
  scope). It isn't in any approved `docs/impl-plan.md` task (rule in `code-quality.md`), and its
  indentation shows it was added by hand outside the formatter.
- **Fix:** remove it. If `.env` loading is ever needed, go through requirements → plan first.

### A-07 · Low · The two "duplicate" checks use different case rules

- **Files:** `repository/BookRepository.java:9` vs `model/Book.java:57-58`
- **Evidence:** the pre-check (`…IgnoreCase`) compares with SQL `UPPER()`. The DB constraint
  compares Java `toLowerCase(Locale.ROOT)` values. These disagree for some Unicode text. For
  example, `UPPER('straße') = 'STRASSE' = UPPER('strasse')`, so the pre-check says "duplicate",
  but `lower('straße') ≠ 'strasse'`, so the constraint says "distinct". The result is that
  behaviour depends on which layer catches the duplicate.
- **Fix:** use one normalization for both. For example, have the pre-check query the normalized
  columns (`existsByNormalizedTitleAndNormalizedAuthor(normalize(t), normalize(a))`) via one
  shared `normalize()` helper.

### A-08 · Low · Input edge cases that need a human decision (don't invent requirements)

- Leading/trailing whitespace is not trimmed by the API (`BookService.validateField`), so
  `"Dune"` and `"Dune "` are different books. The UI trims (`app.js:41`), but direct API callers
  don't. The architecture notes this ("does not trim whitespace"), but no requirement decides it.
- `Book` (a JPA entity) doubles as the request/response body (accepted in design review #2).
  Because of Jackson's inferred mutators, a client can send `id` in the body. It's ignored today,
  but a request DTO record would make the contract explicit.
- `updateAuthor` / `delete` do `findById` then `save`/`delete` without a transaction, so there's a
  lost-update window. That's acceptable for the stated single-user scope; record it as a known
  limitation.

### A-09 · Low · UI correctness and UX

- `index.html:18-21` always shows "API connected" with a green dot, even when `/books` fails.
  Drive it from `loadBooks()` success or failure.
- `app.js:43` shows a generic "Could not save this book." for every failure. The API's specific
  message (`record already exist`, `please check the request payload`) is thrown away. Read
  `(await response.json()).message`.
- `app.js:19` puts `error.message` into `innerHTML`. It's low risk (the message comes from the
  browser or the code), but use `textContent` for consistency with `escapeHtml` elsewhere.

### A-10 · Low · Test infrastructure

- `src/test/resources/application.properties` uses one named in-memory DB
  (`bookshelf-test;DB_CLOSE_DELAY=-1`) with `create-drop`, shared by three different cached Spring
  contexts (`@SpringBootTest` MockMvc, `RANDOM_PORT`, `@DataJpaTest`). Each new context drops and
  recreates the schema under the others. Tests survive only because each one calls `deleteAll()`
  first. Consider a unique DB name per context (e.g. `spring.datasource.generate-unique-name=true`).
- The functional test opens a **visible** Chrome window (commit `925f55b`), and `webdrivermanager`
  downloads drivers at test time. Selenium 4.31's built-in Selenium Manager makes
  `webdrivermanager` redundant. Consider `--headless=new` unless a `-Dui.visible=true` flag is set.
- `BookController.java:7` uses a wildcard import (`org.springframework.web.bind.annotation.*`).
- `.vscode/settings.json` (tracked) hard-codes user-specific paths
  (`C:\Users\vaishali_jain1\.jdks\…`, `C:\Program Files\Java\jdk-21`), so it won't work for other
  contributors.

### What is good in the application code

- Thin controller, logic in `BookService`, a single shared `validateField` (no duplication),
  constructor injection, and a consistent `{"message": …}` error record.
- The DB-level unique constraint really exists and fires. It's visible in the test log:
  `Unique index or primary key violation: … ON PUBLIC.BOOK(NORMALIZED_TITLE, NORMALIZED_AUTHOR)`.
- Nullable shadow columns correctly avoid an `ALTER TABLE … NOT NULL` failure on the existing file DB.
- The UI escapes book data (`escapeHtml`), so there's no stored XSS.
- Spring Data derived queries parameterize all inputs (no SQL injection). `open-in-view=false` is set.
- 45 JUnit tests cover every requirement path, and all pass.

---

## 2c. Part 3 — SDLC output, docs, and delivery (PR #2)

### D-01 · High · Docs claim results that couldn't be reproduced today

- **Files:** `CHANGELOG.md` (Verification), `docs/pr.md` (rerun note, Test Evidence), `docs/verify.md`
- **Evidence:** all three state "52 total, 0 failures". The local run on 2026-12-31 gave
  **51 passed, 1 failed** (A-01), consistently. CI passes, so the claim is true only for the CI
  environment. The verify step's "independently reproduced" evidence didn't catch that the UI test
  depends on the environment.
- **Fix:** after fixing A-01, re-run on both Windows and CI. Have `verify-skill` record the
  environment (OS, browser version, headless or not) next to every test count.

### D-02 · Medium · The design decision on the concurrency test was marked done but isn't guaranteed

- **Files:** `CHANGELOG.md` ("`CyclicBarrier`-forced genuinely concurrent duplicate `POST`s"),
  `docs/review.md` (Correctness/Test Coverage **Pass**), `docs/verify.md`
- **Evidence:** see A-02. The barrier placement doesn't meet design review finding #4. Neither
  code review (Step 6) nor verify (Step 7, which must "cross-check design-review decisions") caught
  it, in either the original run or the rerun.
- **Fix:** fix A-02, correct the CHANGELOG wording, and add a line to `code-review-skill` /
  `verify-skill`: "For each design-review decision marked Fixed/Accepted, cite the exact code line
  that satisfies it."

### D-03 · High · PR #2 contains far more than US-106

- **Evidence:** `gh pr view 2` shows base `main`, **37 commits, 74 files**. `git log origin/main..HEAD`
  includes:
  - all of US-102 (`94f0aef` … `6a35673`). Branch `us-102-filter-update-delete-books` was never
    merged into `main`.
  - the Copilot→Claude Code conversion and all `.claude/` tooling (`6128f36`, `320de8a`, `db19c63`, …)
  - deletion of `.github/agents/*` and `copilot-instructions.md`
  - the CI workflow (`14696a9`) and orchestrator tooling (`0c59b18`, `36c49b2`), committed _after_
    the US-106 step 8 commit and already pushed

  `docs/pr.md` "Changes Made" describes only the US-106 files. A reviewer approving "US-106"
  would also be approving all of US-102 and the tooling, without review. This also breaks the
  git rule "each story on its own branch".

- **Fix:** either (a) merge US-102 (its own PR) and the tooling (its own PR) into `main` first, then
  rebase `us-106-unique-book-constraint` on the new `main` so PR #2 shows only US-106. Or
  (b) retitle PR #2 and rewrite `docs/pr.md` to honestly list every included change.
  Option (a) is recommended. Rebasing a pushed branch needs a force-push, which the hook and
  `git.md` forbid without explicit human confirmation, so get that confirmation first.

### D-04 · Medium · A "Fail" checklist result didn't block the PR

- **Evidence:** `docs/review.md` records Dependency Safety as **Fail** in every dated entry, but the
  workflow continued to Step 7/8 and the PR is open. This is the process side of F-13 (orchestrator
  ignores `fail` rows) and A-05.
- **Fix:** F-13 (`fail` → `Status: blocked`), plus a human waiver recorded in the approval log
  (F-05) if a Fail is knowingly accepted.

### D-05 · Medium · Requirements gaps found by the code

- No requirement defines PUT behaviour when the new author creates a duplicate (A-03).
- No requirement covers whitespace trimming (A-08).
- US-106 requires that duplicates be impossible "even under concurrent requests", but legacy rows
  with NULL normalized columns are not protected (A-03). The design review accepted this, but
  `docs/requirements.md` doesn't list it as out of scope.
- **Fix:** run `/sdlc-requirements` for a `US-106.1 (amendment)` (or a new story) covering these
  three points, and get explicit approval.

### D-06 · Low · README and doc maintenance

- `README.md:42-44` is stale: "intentionally minimal, with a known validation gap left in on
  purpose" (fixed in US-102), and "`docs/requirements.md` — US-101 written up as your baseline
  story" (it now holds US-101/102/106). The MCP section repeats the F-17 drift.
- The SDLC docs total about 4,300 lines for about 300 lines of production code. The reruns appended
  long "no changes" sections to all eight documents. Consider a rule that a no-change rerun adds a
  one-line dated note, not a full section.
- `docs/pr.md` begins with a "rerun note" before **Summary**, and `--body-file docs/pr.md` puts it
  at the top of the PR description. Move it to the end or into a PR comment.
- `data/bookshelf.trace.db` is an old (2026-10-08) lock error from a different repo path
  (`…/bookshelf-api/`). It's harmless and gitignored, so it can be deleted.

---

## 3. Session management summary

| Concern                                  | Current mechanism                                     | Gap                                                    |
| ---------------------------------------- | ----------------------------------------------------- | ------------------------------------------------------ |
| Resume after a gate, same session        | Main conversation relays the answer via `SendMessage` | Depends on nested-agent support (F-04)                 |
| Resume in a new session / after `/clear` | "resume" → earliest incomplete or unapproved step     | Approvals aren't saved anywhere (F-05)                 |
| Knowing which step is done               | `US-xxx step N` commits (convention)                  | Not machine-checked; direct mode doesn't commit (F-14) |
| Context on session start                 | CLAUDE.md + rules auto-loaded                         | No SessionStart hook showing workflow state            |
| Environment prerequisites                | `settings.local.json` sets `JAVA_HOME`                | Node isn't checked; hooks fail silently (F-01)         |

---

## Remediation checklist

Do the items in order. Each one references the finding above.

**Application and delivery: fix before PR #2 is merged**

- [ ] **A-05** Bump `tomcat.version` to ≥ 11.0.29 and `httpclient5.version` to ≥ 5.6.4; the OSV audit must exit 0.
- [ ] **A-01** Fix the UI test's wait condition; confirm it passes on Windows (visible Chrome) and in CI.
- [ ] **A-02** Add a deterministic HTTP-level DB-constraint test (spy the pre-check); correct the concurrency test's Javadoc.
- [ ] **D-03** Split PR #2: merge US-102 and the tooling separately, then rebase US-106 (needs explicit human OK for the force-push), or rewrite `docs/pr.md` to cover everything.
- [ ] **D-05 / A-03** Get a requirement decision for PUT duplicates, whitespace, and legacy rows; then implement the pre-check plus a legacy-row backfill.
- [ ] **A-04** Name the unique constraint; log and match on it in the handler.
- [ ] **A-06** Remove the unused `dotenv-java`.
- [ ] **D-01 / D-02** Correct the CHANGELOG, `docs/pr.md`, and `docs/verify.md` claims after the fixes; add the "cite the code line for each design decision" rule to the review/verify skills.
- [ ] **A-07 – A-10, D-06** Low-priority code, UI, test-infra, and README clean-ups.

**Claude Code setup**

- [ ] **F-01** Install Node.js LTS; restart; add `|| exit 2` to the PreToolUse command; re-run Appendix A with real `node`.
- [ ] **F-02** Add `permissions.ask` for `git push` / `gh pr create` and `deny` for `gh pr merge`.
- [ ] **F-03 / F-06** Harden the destructive and secret regexes; strip quoted text before the false-positive patterns.
- [ ] **F-04** Smoke-test the nested orchestrator; restore a main-conversation driver if nesting doesn't work.
- [ ] **F-05** Add a durable approval record (`docs/approvals.md` or a commit trailer) and update the resume rule.
- [ ] **F-07 / F-10** Remove the invalid `jira` entry and the unused `github` MCP server (or replace them with supported, pinned servers).
- [ ] **F-08** Add `Edit` to `code-review-agent`.
- [ ] **F-09** Make `osv_audit.py` exit 2 on any unexpected exception.
- [ ] **F-13** Map checklist `fail` to `Status: blocked`; orchestrator hands back with a rework proposal.
- [ ] **F-14** Add commit and prerequisite-approval instructions to the direct `sdlc-*` commands.
- [ ] **F-15** Resolve the `checklist.xlsx` precedence (drop the clause or add an extractor script).
- [ ] **F-16** Orchestrator passes the base branch to subagents.
- [ ] **F-11 / F-12** Pin prettier and MCP versions; make formatter failures visible; drop `shell: true` string building.
- [ ] **F-17** Bring CLAUDE.md, `secrets.md`, and README in line with the final config.
- [ ] **F-18** Commit the pending `.claude/rules/git.md` change.
- [ ] **F-19** Add a hook unit test plus a CI job for `.claude/**`.
- [ ] **F-20 / F-21** Clean up wording; optionally set per-agent `model:`, `argument-hint:`, and `$schema`.

---

## Appendix A — PreToolUse hook test matrix

**Status after remediation:** Node.js was later installed and the _original_ hook was run for real
against these same 32 cases. It matched the Python port exactly (10 OK, 20 GAP, 2 NO-GATE), so the
table below is accurate for the original hook. The hardened hook gives **30 OK, 0 GAP** on the
same cases; the 2 `NO-GATE` rows are now covered by `permissions.ask` in `settings.json`, which has
not yet been exercised live. `.claude/hooks/pre-tool-use.test.js` (82 tests) is the maintained
version of this matrix.

The table below is the **original** result, from a Python port of `pre-tool-use.js` with its
regexes copied verbatim, run on 2026-12-31 before Node.js was available. `GAP` = behaviour differs
from what the rules intend. `NO-GATE` = an approval-gated command with no technical gate.

| Result  | Expected | Got   | Command                                                      |
| ------- | -------- | ----- | ------------------------------------------------------------ |
| OK      | block    | block | `rm -rf src`                                                 |
| GAP     | block    | allow | `rm -fr src`                                                 |
| GAP     | block    | allow | `rm -r -f src`                                               |
| GAP     | block    | allow | `rm --recursive --force src`                                 |
| OK      | allow    | allow | `rm -rf target`                                              |
| OK      | block    | block | `rm -rf target src`                                          |
| OK      | block    | block | `git push --force origin main`                               |
| GAP     | block    | allow | `git push -f origin main`                                    |
| GAP     | block    | allow | `git push origin +main`                                      |
| OK      | block    | block | `git reset --hard HEAD~1`                                    |
| GAP     | block    | allow | `git clean -fdx`                                             |
| GAP     | block    | allow | `git checkout -- .`                                          |
| GAP     | block    | allow | `git restore .`                                              |
| GAP     | block    | allow | `git branch -D us-106`                                       |
| OK      | block    | block | `Remove-Item -Recurse -Force src`                            |
| GAP     | block    | allow | `Remove-Item -Force -Recurse src`                            |
| OK      | block    | block | `Remove-Item src -Recurse -Force`                            |
| OK      | block    | block | `cat .env`                                                   |
| OK      | block    | block | `Get-Content .env`                                           |
| GAP     | block    | allow | `grep TOKEN .env`                                            |
| GAP     | block    | allow | `sed -n 1p .env`                                             |
| GAP     | block    | allow | `Select-String -Path .env -Pattern TOKEN`                    |
| GAP     | block    | allow | `python -c "print(open('.env').read())"`                     |
| GAP     | block    | allow | `cp .env leak.txt`                                           |
| OK      | block    | block | `echo $GITHUB_PERSONAL_ACCESS_TOKEN`                         |
| GAP     | block    | allow | `env`                                                        |
| GAP     | block    | allow | `Get-ChildItem env:`                                         |
| GAP     | block    | allow | `printenv`                                                   |
| NO-GATE | gate     | allow | `git push -u origin us-106-unique-book-constraint`           |
| NO-GATE | gate     | allow | `gh pr create --base main --body-file docs/pr.md`            |
| GAP     | allow    | block | `git commit -m "docs: explain why we never use --no-verify"` |
| GAP     | allow    | block | `grep -rn "drop table" docs`                                 |

Totals: 10 OK · 20 GAP · 2 NO-GATE (32 cases).

## Appendix B — Environment check (2026-12-31)

| Tool     | Found                                          | Used by                                     |
| -------- | ---------------------------------------------- | ------------------------------------------- |
| `node`   | **not found**                                  | both hooks                                  |
| `npx`    | **not found**                                  | PostToolUse Prettier, `github` MCP          |
| `mvn`    | `C:\software\apache-maven-3.9.9-bin\…\mvn.cmd` | PostToolUse Spotless, tests, `osv_audit.py` |
| `python` | `…\Python314\python.exe`                       | `osv_audit.py`, `.docx` extraction          |
| `gh`     | `C:\Program Files\GitHub CLI\gh.exe`           | `pr-skill`                                  |
| `uvx`    | `…\.local\bin\uvx.exe`                         | `mcp-atlassian` MCP                         |

MCP status this session: `github` → `CONNECTION_CLOSED`; `jira` → `CONNECT_TIMEOUT`.

## Appendix C — Execution evidence (2026-12-31, JDK 17.0.2, Windows 11, Maven 3.9.9)

**`mvn -B test` (full suite):**

| Test class                       | Run | Fail  | Notes                                                                          |
| -------------------------------- | --- | ----- | ------------------------------------------------------------------------------ |
| `BookConcurrencyTest`            | 1   | 0     | Log shows H2 unique-index violation on `(NORMALIZED_TITLE, NORMALIZED_AUTHOR)` |
| `BookControllerTest`             | 24  | 0     |                                                                                |
| `GlobalExceptionHandlerTest`     | 1   | 0     |                                                                                |
| `BookRepositoryTest`             | 2   | 0     |                                                                                |
| `BookServiceTest`                | 17  | 0     |                                                                                |
| **JUnit subtotal**               | 45  | 0     |                                                                                |
| `BookApiFunctionalTest` (TestNG) | 7   | **1** | `uiAddBookThroughFormUpdatesShelfAndCount`: `expected [Dune] but found []`     |
| **Result**                       | 52  | **1** | `BUILD FAILURE`                                                                |

**`mvn -B test -Dtest=BookApiFunctionalTest`**, two more runs: the same failure both times (3/3 overall).

**CI (PR #2, `gh pr view 2`):** "Build and run tests" = SUCCESS. Base `main`, 37 commits, 74 files, OPEN.

**`osv_audit.py`:** 181 coordinates audited (62 compile / 106 test / 13 runtime) → 2 vulnerable, exit 1 (see A-05).

**Not verified:** the live `./data/bookshelf` DB schema and its legacy-row count. A running
`mvn spring-boot:run` instance (PID 15068) holds the H2 file lock, and it was deliberately left
running. To check after stopping it:
`SELECT COUNT(*) FROM BOOK WHERE NORMALIZED_TITLE IS NULL;` and
`SELECT * FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS WHERE TABLE_NAME='BOOK';`.
