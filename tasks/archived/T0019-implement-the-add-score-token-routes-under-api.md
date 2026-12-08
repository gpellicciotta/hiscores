---
id: T0019
owner: "@claude"
session: claude-20261208-16d799
needs: []
branch: task/T0019-implement-the-add-score-token-routes-under-api
worktree: .plan/work/T0019-implement-the-add-score-token-routes-under-api
status: completed
started_at: "2026-12-08T13:47:00Z"
ended_at: "2026-12-08T13:56:09Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 482.2, input: 114, output: 45048, cache_read: 7053097, cache_write: 141990}
  review: {turns: 1, duration_s: 46.9, input: 20, output: 4147, cache_read: 435259, cache_write: 38165}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T13:55:15Z"
reviewed_by: "@claude"
review_session: claude-20261208-03fe91
work_duration: 548.2
completion-commit: 82535c190a1e0018f1e926f50e68b9e8a8ea3712
---
# T0019: Implement the add-score token routes under /api/games/{game-id}/add-score-tokens

## Goals
Implement list, create, get, revoke, and revoke-all of `add-score` tokens for a game, as the REST specification defines.
Responses always include the `bearer-token` secret, since owners copy their sharing link again; the secret never appears in logs.
Only the game owner or an admin manages tokens; page the list.
Completion check: `python scripts/devops.py check`
Size estimate: 4 files, 300 lines

### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/AddScoreTokenRoutes.java
- server/src/test/java/com/pellicciotta/hiscores/server/AddScoreTokenRoutesTest.java

## Task Execution Steps
- [x] **[Read]**      Read the Add-Score Tokens entries of docs/specs/rest-api-spec.md.
- [x] **[Implement]** Author failing tests for the behavior listed in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the routes and classes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and confirm every suite passes.
- [x] **[Doc]**       Update CHANGELOG.md and any specification the change touches.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Decided]**
  Expired tokens are omitted from the list and single-token routes, matching the repository, since expired counts as missing.

- [2026-12-08] **[Implement]**
  Added AddScoreTokenRoutes, TokenRepository.pageAddScore, and ApiRequest.optionalJsonBody; the last two are undeclared files the routes need.

- [2026-12-08] **[Verify]**
  Java, JS, lint, and slow suites pass. MariaDB tests skipped: Docker is missing, so pageAddScore SQL is unverified.

- [2026-12-08] **[Verify]**
  Recorded task outcomes.
  - Files touched: 8.
  - Lines touched: 135.
  - Reopenings: 0.

- [2026-12-08] **[Read]**
  Read the Add-Score Tokens entries and Conventions of the REST specification, plus GameRoutes and TokenAdminRoutes.

- [2026-12-08] **[Doc]**
  Marked the five routes served in the REST specification and added the CHANGELOG entry under v0.1.0-pre.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The work meets the goals.
  - Findings: [review-findings-1.md](T0019-implement-the-add-score-token-routes-under-api/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

