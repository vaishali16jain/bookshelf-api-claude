# Secrets Rules

- Never read or print `.env` or `.env.*` — also enforced by the `permissions.deny` list in
  `.claude/settings.json`.
- Jira, Confluence, and GitHub credentials are supplied only via the `JIRA_URL`, `JIRA_USERNAME`,
  `JIRA_API_TOKEN`, `CONFLUENCE_URL`, `CONFLUENCE_USERNAME`, `CONFLUENCE_API_TOKEN`, and
  `GITHUB_PERSONAL_ACCESS_TOKEN` environment variables consumed by the
  `mcp-atlassian` and `github` MCP servers configured in `.mcp.json`. Never hardcode, log, or
  echo these values.
- Before staging or committing, review what's included (`git status` after a broad `git add`)
  and double-check file contents if anything looks like it could contain a secret, even when
  the filename looks innocuous.
