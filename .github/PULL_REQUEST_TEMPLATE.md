## Summary
<!-- Briefly describe what this PR changes and why. -->

- **Related Issue / Slice:** <!-- e.g. Closes #12 -->
- **RFC / ADR Link (if applicable):** <!-- e.g. docs/rfc-001-...md -->

## Pre-Deployment Checklist
- [ ] Self-reviewed the full PR diff line-by-line (no debug logs, secrets, or hardcoded URLs).
- [ ] Flyway migrations (if any) are backward-compatible (Expand-and-Contract for destructive changes) and verified against clean + existing schemas.
- [ ] Critical business path unit/integration tests and `ApplicationModules.verify()` pass (`Build & Test` CI check green).
- [ ] Rollback safety confirmed: the previous container image can still run cleanly against the current database schema.
- [ ] New environment variables or secrets (if any) are documented and added to target `.env` / secret manager before merge.
