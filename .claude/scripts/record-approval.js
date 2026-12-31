#!/usr/bin/env node
// Appends one validated row to docs/approvals.md.
// Usage: node .claude/scripts/record-approval.js <story> <gate> <decision> "<verbatim quote>"
const fs = require("fs");
const path = require("path");

const GATES = ["requirements", "plan", "push-pr", "waiver"];
const DECISIONS = ["approved", "waived", "rejected"];

function formatRow(story, gate, decision, quote, date) {
  if (!story || !/^[\w.-]+$/.test(story)) {
    throw new Error(`invalid story "${story}" (letters, digits, . _ - only)`);
  }
  if (!GATES.includes(gate)) {
    throw new Error(`invalid gate "${gate}" (one of: ${GATES.join(", ")})`);
  }
  if (!DECISIONS.includes(decision)) {
    throw new Error(`invalid decision "${decision}" (one of: ${DECISIONS.join(", ")})`);
  }
  if (!quote || !quote.trim()) {
    throw new Error("the verbatim quote must not be empty");
  }
  const safeQuote = quote.trim().replace(/\r?\n/g, " ").replace(/\|/g, "\\|");
  return `| ${story} | ${gate} | ${decision} | ${date} | ${safeQuote} |`;
}

function today() {
  return new Date().toISOString().slice(0, 10);
}

function main(argv) {
  const [story, gate, decision, ...rest] = argv;
  const row = formatRow(story, gate, decision, rest.join(" "), today());
  const file = path.join(__dirname, "..", "..", "docs", "approvals.md");
  let text = fs.readFileSync(file, "utf8");
  if (!text.endsWith("\n")) text += "\n";
  fs.writeFileSync(file, text + row + "\n");
  console.log(row);
}

if (require.main === module) {
  try {
    main(process.argv.slice(2));
  } catch (e) {
    console.error(`record-approval: ${e.message}`);
    process.exit(1);
  }
}

module.exports = { formatRow, GATES, DECISIONS };
