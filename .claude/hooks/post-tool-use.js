#!/usr/bin/env node
// PostToolUse formatter: routes the created/edited file to the right formatter by extension.
// Claude Code passes the completed tool call as JSON on stdin (tool_input.file_path).
//
// Failure handling: a Java formatting failure usually means a syntax error Claude just
// introduced, so it exits 2 (stderr is shown to Claude). Prettier failures are only warnings.

const { spawnSync } = require('child_process');
const fs = require('fs');
const path = require('path');

const projectDir = process.env.CLAUDE_PROJECT_DIR || path.resolve(__dirname, '..', '..');

// Pinned so formatting is reproducible and a new upstream release is never run on every edit.
const PRETTIER = 'prettier@3.10.3';

// The path is interpolated into a shell command, so only formatter-safe characters are allowed.
// This excludes quotes, $, backticks, ;, &, | and newlines.
const SAFE_PATH = /^[\w\-. :\\/()]+$/;

function run(command) {
  const result = spawnSync(command, { cwd: projectDir, shell: true, encoding: 'utf8' });
  if (result.status !== 0) {
    return `Formatter failed: ${command}\n${result.stdout || ''}${result.stderr || ''}\n`;
  }
  return null;
}

function escapeRegex(text) {
  return text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

function isInsideProject(filePath) {
  const relative = path.relative(projectDir, filePath);
  return relative !== '' && !relative.startsWith('..') && !path.isAbsolute(relative);
}

let raw = '';
process.stdin.setEncoding('utf8');
process.stdin.on('data', (chunk) => (raw += chunk));
process.stdin.on('end', () => {
  let filePath;
  try {
    const event = JSON.parse(raw);
    filePath = event.tool_input && event.tool_input.file_path;
  } catch {
    filePath = raw.trim();
  }

  if (!filePath) {
    process.exit(0);
  }
  filePath = path.resolve(projectDir, filePath);
  if (!fs.existsSync(filePath) || !isInsideProject(filePath)) {
    process.exit(0);
  }
  if (!SAFE_PATH.test(filePath)) {
    process.stderr.write(`Skipping formatter: unsafe characters in path ${filePath}\n`);
    process.exit(0);
  }

  let failure = null;
  let failureIsFatal = false;
  switch (path.extname(filePath).toLowerCase()) {
    case '.java':
      // Format only the edited file; the pom's includes still limit Spotless to src/**.
      failure = run(
        `mvn -q -f "${path.join(projectDir, 'pom.xml')}" com.diffplug.spotless:spotless-maven-plugin:apply ` +
          `"-DspotlessFiles=${escapeRegex(filePath)}"`,
      );
      failureIsFatal = true;
      break;
    case '.js':
    case '.html':
    case '.css':
    case '.md':
    case '.json':
      failure = run(`npx --yes ${PRETTIER} --write "${filePath}"`);
      break;
    default:
    // no formatter for this file type
  }

  if (failure) {
    process.stderr.write(failure);
    process.exit(failureIsFatal ? 2 : 0);
  }
  process.exit(0);
});
