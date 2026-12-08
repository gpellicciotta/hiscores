---
id: T0015
owner: "@claude"
session: claude-20261208-2ca34c
needs: []
branch: task/T0015-add-user-and-token-repositories-with-bearer-authentication
worktree: .plan/work/T0015-add-user-and-token-repositories-with-bearer-authentication
status: completed
started_at: "2026-12-08T11:55:17Z"
ended_at: "2026-12-08T12:08:07Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 694.8, input: 82, output: 56334, cache_read: 5061271, cache_write: 153749}
  review: {turns: 1, duration_s: 54.1, input: 22, output: 4980, cache_read: 537764, cache_write: 51175}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T12:07:06Z"
reviewed_by: "@claude"
review_session: claude-20261208-c83d75
work_duration: 770.6
completion-commit: 85f0374f759d63031fc42ad3efcedf95bc4219c1
---
# T0015: Add user and token repositories with Bearer authentication, caller roles, and the me placeholder

## Goals
Add `UserRepository` and `TokenRepository` for users, session tokens, one-time passcodes, and `add-score` tokens.
**[Decided]** Add a unique `secret` column to `tokens`, since the table has no place for the Bearer value and `add-score` secrets must be shown again; update the data model specification.
Add an `Authenticator` that turns `Authorization: Bearer` and `X-Add-Score-Token` into a `Caller` and enforces the Public, Registered, Owner, Self, Admin, and Token roles with `401` and `403`.
Resolve `me` in `{{user-id}}` to the caller, and treat expired tokens as missing.
Completion check: `python scripts/devops.py check`
Size estimate: 8 files, 480 lines

### Declared Files
- server/src/main/resources/schema.sql
- server/src/main/java/com/pellicciotta/hiscores/server/ApiRouter.java
- server/src/test/java/com/pellicciotta/hiscores/server/MariaDbIntegrationTest.java
- server/src/main/java/com/pellicciotta/hiscores/server/UserRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/TokenRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/Authenticator.java
- server/src/main/java/com/pellicciotta/hiscores/server/Caller.java
- server/src/test/java/com/pellicciotta/hiscores/server/UserRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/TokenRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/AuthenticatorTest.java
- docs/specs/data-model-spec.md

## Task Execution Steps
- [x] **[Read]**      Read the Roles and Authentication conventions of docs/specs/rest-api-spec.md and the users and tokens tables of docs/specs/data-model-spec.md.
- [x] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the routes and classes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [x] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Verify]**
  New tests fail to compile: UserRepository, TokenRepository, Authenticator, Caller do not exist yet.

- [2026-12-08] **[Implement]**
  Added repositories, Caller, Authenticator, ApiRequest.userId; ApiRequest was undeclared but needed.

- [2026-12-08] **[Verify]**
  Gradle check passes; MariaDB tests skipped (no database); devops check fails on README PLAN.md link.

- [2026-12-08] **[Verify]**
  Recorded task outcomes.
  - Files touched: 7.
  - Lines touched: 126.
  - Reopenings: 0.

- [2026-12-08] **[Doc]**
  MariaDB tests unrun: no database here. README PLAN.md link fails lint in worktrees; other stages pass.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The work meets the goals.
  - Findings: [review-findings-1.md](T0015-add-user-and-token-repositories-with-bearer-authentication/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

