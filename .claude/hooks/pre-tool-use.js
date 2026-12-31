#!/usr/bin/env node
// PreToolUse safety gate: blocks destructive shell commands and obvious secret leakage.
// Claude Code passes the pending tool call as JSON on stdin; exit code 2 blocks the call
// and the stderr message is shown to Claude.
//
// The decision logic lives in `evaluate()` so it can be unit-tested (pre-tool-use.test.js).

// Matched against the command with allowed `rm` segments and quoted text of "harmless" commands
// (commit messages, grep patterns, echo) removed, so merely *mentioning* a dangerous string is
// not blocked.
const destructivePatterns = [
  // rm with a recursive flag anywhere (-r, -rf, -fr, -R, --recursive), also inside bash -c "...".
  /(?:^|[\s;&|(`"'])rm(?=\s)[^|;&\n]*?(?:\s-[a-zA-Z]*[rR]|\s--recursive\b)/,
  // git push: -f / -fu, --force, --force-with-lease, +refspec, --delete.
  /\bgit\s+push\b[^|;&\n]*(?:\s-[a-z]*f[a-z]*(?=\s|$)|--force(?:-with-lease|-if-includes)?\b|\s\+\S|--delete\b)/i,
  /\bgit\s+reset\b[^|;&\n]*--hard\b/i,
  /\bgit\s+clean\b[^|;&\n]*\s-[a-z]*f/i,
  // Discarding working-tree changes.
  /\bgit\s+checkout\s+\.(?=\s|$)/i,
  /\bgit\s+checkout\b[^|;&\n]*\s--(?=\s|$)/i,
  /\bgit\s+restore\b(?![^|;&\n]*--staged)/i,
  /\bgit\s+branch\b[^|;&\n]*\s-D\b/,
  /\bgit\s+stash\s+(?:drop|clear)\b/i,
  // PowerShell / cmd recursive deletes, any flag order.
  /\b(?:Remove-Item|ri|rm|del|rd|rmdir)\b(?=[^|;&\n]*-Recurse)(?=[^|;&\n]*-Force)/i,
  /\b(?:rd|rmdir)\b[^|;&\n]*\s\/s\b/i,
  /\bdrop\s+table\b/i,
  /\bdrop\s+database\b/i,
  /\btruncate\s+table\b/i,
  /--no-verify\b/i,
];

const secretPatterns = [
  /api[_-]?key\s*[:=]\s*['"][^'"]{8,}/i,
  /secret\s*[:=]\s*['"][^'"]{8,}/i,
  /aws_(access_key_id|secret_access_key)\s*[:=]/i,
  /-----BEGIN (RSA|EC|OPENSSH|PRIVATE) KEY-----/,
  // Printing a credential environment variable: bash $VAR / ${VAR}, PowerShell $env:VAR ...
  /\b(echo|printf|Write-Output|Write-Host)\b[^|;&\n]*?\$(\{|env:)?\w*(TOKEN|SECRET|PASSWORD|API_?KEY)/i,
  // ... or printenv VAR.
  /\bprintenv\s+\w*(TOKEN|SECRET|PASSWORD|API_?KEY)/i,
  // Dumping the whole environment (prints every token): [Environment]::GetEnvironmentVariables().
  /GetEnvironmentVariables\s*\(/i,
  // PowerShell env: drive listing / reads.
  /\b(?:Get-ChildItem|gci|dir|ls|Get-Item|gi)\s+(?:-Path\s+)?['"]?env:/i,
];

// Any command that names a .env / .env.* file as a whole word (cat, grep, sed, cp, python -c ...),
// except the committed template .env.example. Checked on the scrubbed command.
const envFilePattern =
  /(?:^|[\s'"=\/\\(])\.env(?:\.(?!example(?=$|[\s'"|;&)]))[\w-]+)?(?=$|[\s'"|;&)])/im;

// A bare `env`, `printenv`, or `set` prints the whole environment.
const bareEnvDump = /^\s*(?:env|printenv|set)\s*$/i;

// `rm -rf` is allowed only when every target is a build/output directory in the project root.
const allowedRmTargets = /^(\.\/)?(target|data|node_modules)\/?$/;

// Commands whose quoted arguments are text, not something that gets executed.
const textArgCommands =
  /^\s*(?:git\s+(?:commit|log|tag|notes)|grep|egrep|rg|ag|Select-String|sls|echo|Write-Output|Write-Host|printf)\b/i;

function isAllowedRm(segment) {
  const match = segment.match(/^\s*rm\s+(.+?)\s*$/);
  if (!match) {
    return false;
  }
  const targets = match[1].split(/\s+/).filter((token) => !token.startsWith("-"));
  return (
    targets.length > 0 &&
    targets.every((arg) => allowedRmTargets.test(arg.replace(/^['"]|['"]$/g, "")))
  );
}

function splitSegments(command) {
  return command.split(/&&|\|\||[;|\n]/);
}

// Drops allowed `rm -rf <build dir>` segments and blanks quoted text in text-only commands, so
// the pattern checks only see text that could actually run or read something dangerous.
function scrub(command) {
  return splitSegments(command)
    .filter((segment) => !isAllowedRm(segment))
    .map((segment) =>
      textArgCommands.test(segment) ? segment.replace(/"[^"]*"|'[^']*'/g, '""') : segment,
    )
    .join(" ; ");
}

// Returns null when the command is allowed, or a human-readable reason when it must be blocked.
function evaluate(command) {
  const scrubbed = scrub(command);

  for (const pattern of destructivePatterns) {
    if (pattern.test(scrubbed)) {
      return `command matches destructive pattern ${pattern}.`;
    }
  }

  for (const pattern of secretPatterns) {
    if (pattern.test(command)) {
      return `command appears to expose a secret (pattern ${pattern}).`;
    }
  }

  if (envFilePattern.test(scrubbed)) {
    return `command references a .env file (pattern ${envFilePattern}).`;
  }

  if (splitSegments(command).some((segment) => bareEnvDump.test(segment))) {
    return "command would print the whole environment, including credentials.";
  }

  return null;
}

module.exports = { evaluate };

if (require.main === module) {
  let raw = "";
  process.stdin.setEncoding("utf8");
  process.stdin.on("data", (chunk) => (raw += chunk));
  process.stdin.on("end", () => {
    let command = raw;
    try {
      const event = JSON.parse(raw);
      command = (event.tool_input && event.tool_input.command) || "";
    } catch {
      // not JSON, treat raw input as the literal command text
    }

    const reason = evaluate(command);
    if (reason) {
      process.stderr.write(`BLOCKED: ${reason}\n`);
      process.exit(2);
    }
    process.exit(0);
  });
}
