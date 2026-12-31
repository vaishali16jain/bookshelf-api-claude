# Secrets Rules

- Never read or print `.env` or `.env.*` — also enforced by the `permissions.deny` list in
  `.claude/settings.json`.
- Jira and Confluence credentials are supplied only via the `JIRA_URL`, `JIRA_USERNAME`,
  `JIRA_API_TOKEN`, `CONFLUENCE_URL`, `CONFLUENCE_USERNAME`, and `CONFLUENCE_API_TOKEN`
  environment variables consumed by the `mcp-atlassian` MCP server configured in `.mcp.json`.
  GitHub access goes through the `gh` CLI's own login. Never hardcode, log, or echo these values.
- Before staging or committing, review what's included (`git status` after a broad `git add`)
  and double-check file contents if anything looks like it could contain a secret, even when
  the filename looks innocuous.
