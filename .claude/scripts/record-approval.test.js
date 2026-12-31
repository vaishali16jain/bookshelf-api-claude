const test = require("node:test");
const assert = require("node:assert");
const { formatRow } = require("./record-approval.js");

const D = "2026-12-31";

test("formats a normal row", () => {
  assert.strictEqual(
    formatRow("US-107", "plan", "approved", "I approve the plan", D),
    "| US-107 | plan | approved | 2026-12-31 | I approve the plan |",
  );
});

test("keeps apostrophes and escapes pipes", () => {
  const row = formatRow("US-107", "push-pr", "approved", "I approve, let's go | now", D);
  assert.ok(row.includes("let's go \\| now"));
});

test("flattens newlines in the quote", () => {
  assert.ok(!formatRow("US-1", "plan", "approved", "a\nb", D).includes("\n"));
});

test("rejects bad gate, decision, story and empty quote", () => {
  assert.throws(() => formatRow("US-1", "push_pr", "approved", "x", D), /invalid gate/);
  assert.throws(() => formatRow("US-1", "plan", "yes", "x", D), /invalid decision/);
  assert.throws(() => formatRow("US 1", "plan", "approved", "x", D), /invalid story/);
  assert.throws(() => formatRow("US-1", "plan", "approved", "  ", D), /quote/);
});
