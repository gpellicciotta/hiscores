---
task: T0019
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T13:56:06Z
reviewed_commit: "e521913"
base_commit: "4a41c90"
branch: task/T0019-implement-the-add-score-token-routes-under-api
session: claude-20261208-03fe91
session_agent: claude-code
session_created_at: 2026-12-08T13:55:16Z
---
# Review Findings: Task T0019 (Round 1)

## Summary
The work meets the goals. `AddScoreTokenRoutes` serves list, create, get, revoke one, and revoke all under `/api/games/{{game-id}}/add-score-tokens`, as the REST specification defines.

- Every answer that shows a token carries `bearer-token`. The routes log nothing, so the secret never reaches a log.
- `managedGame` limits access to the game owner or an admin. A recycled game stays hidden from everyone else, as in the game routes.
- The list pages through `Paging`, oldest first. `createAddScore` takes an optional `expiry-time`, which must be a future UTC-offset timestamp or `null`. An empty or blank body is allowed. Unknown fields return `400 invalid-body`.
- Revoke and get return `404 unknown-token` for a token of another game, a session token, or an expired token. Revoke-all returns `204` even when no token exists.
- The spec table marks the five routes `served`, and `CHANGELOG.md` has an entry.

Verification I ran in the worktree:
- `./gradlew :server:test --tests '*AddScoreTokenRoutesTest' --tests '*ApiRequestTest' --tests '*ServerEndToEndTest'` passed. `AddScoreTokenRoutesTest` ran 24 tests with 0 failures and 0 skipped.
- `python scripts/devops.py check` stopped at the markdown lint check with `README.md:41` `MD014`: `PLAN.md` does not resolve. The worktree has no `PLAN.md` and this branch does not touch `README.md`, so the cause is the worktree layout, not this change.

## Defects
None.

## Process Gaps
- Non-blocking: `TokenRepository.pageAddScore` was never run against MariaDB. Docker was missing, so `TokenRepositoryIntegrationTest` skipped, which the Execution Log states. By reading, the SQL and its bind order look right: the game id is index 1, the expiry cutoff is index 2, then `fetch.bind` starts at 3. Run the integration suite once Docker is available.
- Non-blocking: `ApiRequest.java`, `TokenRepository.java`, and four test files are not in the Declared Files. The Execution Log records the `ApiRequest` and `TokenRepository` additions. Add the rest to the log or the declaration for the audit trail.
- Non-blocking: the Execution Log says "Files touched: 8", but the branch diff touches 11 files.

## Required Rework
None.
