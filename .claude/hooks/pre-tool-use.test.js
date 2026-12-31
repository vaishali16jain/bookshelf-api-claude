// Unit tests for the PreToolUse safety gate. Run with: node --test ".claude/hooks/*.test.js"
// (a bare directory argument works on some Node versions only; use the glob.)
const test = require("node:test");
const assert = require("node:assert/strict");
const { spawnSync } = require("node:child_process");
const path = require("node:path");
const { evaluate } = require("./pre-tool-use.js");

const mustBlock = [
  // recursive deletes, any flag order
  "rm -rf src",
  "rm -fr src",
  "rm -r -f src",
  "rm -r src",
  "rm --recursive --force src",
  "rm -rf target src",
  'bash -c "rm -rf src"',
  "Remove-Item -Recurse -Force src",
  "Remove-Item -Force -Recurse src",
  "Remove-Item src -Recurse -Force",
  "rd /s /q src",
  // git history / working tree
  "git push --force origin main",
  "git push -f origin main",
  "git push -fu origin main",
  "git push --force-with-lease origin main",
  "git push origin +main",
  "git push origin --delete old-branch",
  "git reset --hard HEAD~1",
  "git clean -fdx",
  "git checkout -- .",
  "git checkout .",
  "git checkout -- src/Foo.java",
  "git restore .",
  "git restore src/Foo.java",
  "git branch -D us-106-unique-book-constraint",
  "git stash drop",
  "git stash clear",
  // database
  "echo 'x' | h2 -sql \"DROP TABLE book\"",
  // secrets
  "cat .env",
  "Get-Content .env",
  "grep TOKEN .env",
  "sed -n 1p .env",
  "Select-String -Path .env -Pattern TOKEN",
  "python -c \"print(open('.env').read())\"",
  "cp .env leak.txt",
  "cat .env.local",
  "echo $GITHUB_PERSONAL_ACCESS_TOKEN",
  "echo ${JIRA_API_TOKEN}",
  "Write-Output $env:JIRA_API_TOKEN",
  "printenv JIRA_API_TOKEN",
  "env",
  "printenv",
  "set",
  "Get-ChildItem env:",
  "gci Env:",
  "ls env:",
  "[Environment]::GetEnvironmentVariables()",
  "mvn test && env",
  "git commit -m x --no-verify",
];

const mustAllow = [
  "rm -rf target",
  "rm -rf ./target/",
  "rm -rf target data node_modules",
  "rm -f notes.txt",
  "mvn -B test",
  "mvn com.diffplug.spotless:spotless-maven-plugin:apply",
  "git status",
  "git diff origin/main...HEAD",
  "git add docs/pr.md CHANGELOG.md",
  "git add .gitignore",
  'git commit -m "US-106 step 8: PR description and changelog"',
  'git commit -m "docs: explain why we never use --no-verify"',
  'git commit -m "ignore .env files"',
  "git push -u origin us-106-unique-book-constraint",
  "git restore --staged docs/pr.md",
  "git checkout us-106-unique-book-constraint",
  "git checkout -b us-107-new-story",
  "git branch -d merged-branch",
  "git stash",
  "git stash pop",
  'grep -rn "drop table" docs',
  'grep -rn "rm -rf" .claude',
  "cat .env.example",
  "cat README.md",
  "gh pr view 2",
  "python .claude/skills/code-review-skill/scripts/osv_audit.py",
  'node --test ".claude/hooks/*.test.js"',
  "env FOO=bar mvn test",
  "echo hello",
  "ls src/main",
  "Get-ChildItem src",
];

for (const command of mustBlock) {
  test(`blocks: ${command}`, () => {
    assert.ok(evaluate(command), `expected a block reason for: ${command}`);
  });
}

for (const command of mustAllow) {
  test(`allows: ${command}`, () => {
    assert.equal(evaluate(command), null);
  });
}

test("CLI: exits 2 and writes BLOCKED to stderr for a blocked tool call", () => {
  const result = spawnSync(
    process.execPath,
    [path.join(__dirname, "pre-tool-use.js")],
    {
      input: JSON.stringify({
        tool_name: "Bash",
        tool_input: { command: "git reset --hard" },
      }),
      encoding: "utf8",
    },
  );
  assert.equal(result.status, 2);
  assert.match(result.stderr, /^BLOCKED:/);
});

test("CLI: exits 0 for an allowed tool call", () => {
  const result = spawnSync(
    process.execPath,
    [path.join(__dirname, "pre-tool-use.js")],
    {
      input: JSON.stringify({
        tool_name: "Bash",
        tool_input: { command: "mvn -B test" },
      }),
      encoding: "utf8",
    },
  );
  assert.equal(result.status, 0);
});
