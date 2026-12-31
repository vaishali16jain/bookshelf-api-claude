# Git Rules

- Each story is worked on its own `us-xxx-<slug>` branch (e.g. `us-106-unique-book-constraint`).
  The orchestrator-agent works on whichever branch is already checked out and never creates or
  switches branches itself.
- No per-step commits. Make a single commit at the very end of the workflow, right before
  `git push`, containing the code, tests, `CHANGELOG.md`, and the story docs. Review `git status` before
  committing.
- Story docs live in `docs/<story-id>/` (`<story-id>` = `US-<N>`, N the numeric part of the
  Jira key, e.g. SCRUM-10 -> `US-10`) and are committed with the code.
- Prefer new commits over amending; never amend a commit that has already been pushed.
- Never force-push, `git reset --hard`, or discard uncommitted work without checking
  `git status` first and confirming with the human.
- `rm -rf` is blocked by the PreToolUse hook (`.claude/hooks/pre-tool-use.js`) except when every
  target is `target/`, `data/`, or `node_modules/`. Do not try to route around this restriction
  with a different tool or command.
- Pushing the branch and opening the PR is a human approval gate — see
  `.claude/rules/approval-gates.md`. Never run `git push` or `gh pr create` without that
  explicit approval.
