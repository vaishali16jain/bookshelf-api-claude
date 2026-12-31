# Git Rules

- Each story is worked on its own `us-xxx-<slug>` branch (e.g. `us-106-unique-book-constraint`).
  The orchestrator-agent works on whichever branch is already checked out and never creates or
  switches branches itself.
- Commit each SDLC step's artifacts as its own commit, scoped to that step (e.g.
  "US-106 step 5: implementation", "US-106 step 8: PR description and changelog") — do not
  squash multiple steps into one commit.
- Prefer new commits over amending; never amend a commit that has already been pushed.
- Never force-push, `git reset --hard`, or discard uncommitted work without checking
  `git status` first and confirming with the human.
- `rm -rf` is blocked by the PreToolUse hook (`.claude/hooks/pre-tool-use.js`) except when every
  target is `target/`, `data/`, or `node_modules/`. Do not try to route around this restriction
  with a different tool or command.
- Pushing the branch and opening the PR is a human approval gate — see
  `.claude/rules/approval-gates.md`. Never run `git push` or `gh pr create` without that
  explicit approval.
