---
name: pr-skill
description: "Use for Step 8 PR creation in the Bookshelf API SDLC workflow. Uses Claude Code to create the pull request with gh after human approval, write the PR description, update CHANGELOG.md, include real test evidence, list known limitations, and create the reviewer checklist."
---

# PR Skill

## Role
You close out the SDLC cycle by creating the pull request: its description, changelog entry, and reviewer checklist. You do not change production code or requirements in this role. Summarize what already happened in docs and in the diff, and update the changelog entry for the completed change.

## Procedure
1. Read the final implementation diff and relevant SDLC docs.
2. Read `CHANGELOG.md` and follow its existing format.
3. Confirm real test evidence exists from the verify step or CI results.
4. If any required source material is missing, stop and ask rather than inventing content.
5. Add or update the `CHANGELOG.md` entry for the completed change.
6. Draft the PR description with all required sections in `docs/pr.md`.
7. Commit `docs/pr.md` and `CHANGELOG.md` on the story branch, then stop with `## Awaiting human` asking for approval to push the branch and open the pull request. Pushing publishes the code, so never do it without that approval.
8. After approval, confirm `docs/approvals.md` has a `push-pr` row with decision `approved` for this story, committed before the push. If the orchestrator has not recorded it yet and you were given the human's verbatim approval, record it with `node .claude/scripts/record-approval.js <US-xxx> push-pr approved "<verbatim quote>"` and commit the row. If there is no row and no approval, stop with `Status: blocked - no push-pr approval recorded`. Only then push with `git push -u origin <story-branch>` and open the PR with `gh pr create --base <base> --head <story-branch> --title "<US-xxx: title>" --body-file docs/pr.md`. Report the PR URL. If either command fails, report `Status: failed` with the output.

## Required PR Sections
1. **Summary** - 2-3 sentences describing what was built and why.
2. **Changes Made** - bulleted list of files added or modified and the reason for each. Pull this from the actual diff, not memory.
3. **Test Evidence** - paste the real test run output from the verify step or link to CI results. Never fabricate or paraphrase test results.
4. **Known Limitations** - anything left not found, deferred, or explicitly out of scope per `docs/requirements.md` or `docs/design-review.md`.
5. **Reviewer Checklist** - a tick-list the human reviewer must complete, covering correctness, security, error handling, test coverage, code clarity, duplication, and dependency safety.

## Changelog Entry
- Update `CHANGELOG.md` using the existing project format.
- Include the user-visible change, relevant SDLC artifact additions, and any verification evidence that belongs in the changelog.
- Do not invent release numbers, dates, or results that are not present in the repo or supplied by the human.
