---
task: T0017
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T12:31:25Z
reviewed_commit: "8fc5f16"
base_commit: "fc871a9"
branch: task/T0017-implement-the-users-routes-and-the-admin-token
session: claude-20261208-0225f2
session_agent: claude-code
session_created_at: 2026-12-08T12:29:49Z
---
# Review Findings: Task T0017 (Round 1)

## Summary
The work meets every goal. I checked the code against the Users, List Tokens, Revoke a Token, and Paging entries of `docs/specs/rest-api-spec.md`.
- **Users routes:** `GET /api/users`, `GET`, `PUT`, and `DELETE` of `/api/users/{{user-id}}` match the spec on roles, error codes, and body validation.
- **Account deletion:** `delete` and `undo-delete` work as specified. Marking revokes the other sessions and keeps the caller's own. An admin cannot mark or permanently delete their own account.
- **Permanent delete:** the schema keeps scores of other games with `player-name` and sets `player-id` to `NULL` (`ON DELETE SET NULL`). Games, their scores, notifications, and tokens cascade. `deletePermanently` also removes the `add-score` tokens of the user's games, which have no foreign key.
- **Token routes:** `GET /api/tokens` lists session and `add-score` tokens newest first, with expired ones and `current`. It carries no secret or passcode. `DELETE /api/tokens/{{token-id}}` revokes any such token, and a passcode id returns `404`.
- **Paging:** `Paging` implements keyset bookmarks with default 50 and maximum 200. It rejects a bad `page`, a missing or foreign bookmark, and an oversized `page-size` with `400 invalid-parameter`.
- **Docs:** `CHANGELOG.md` and `rest-api-spec.md` are updated.

Verification I ran in the worktree:
- `./gradlew :server:test --rerun`: passes, including `UserRoutesTest` (31 tests), `TokenAdminRoutesTest` (15), and `ServerEndToEndTest` (12).
- `./gradlew :server:check`: passes, including checkstyle and spotless.
- `python scripts/devops.py check`: fails only on `README.md:41 MD014`, the `PLAN.md` link that does not resolve inside a worktree. The Execution Log reports the same failure and cause, and the diff does not touch `README.md`.

I could not run the DB-gated `UserAdminIntegrationTest`, because Docker is not available here. The SQL in `UserRepository.page`, `deletePermanently`, and `TokenRepository.page` was therefore reviewed by reading only.

## Defects
None.

## Process Gaps
- `UserAdminIntegrationTest` covers the SQL paths (permanent delete, keyset paging, token listing joins) but was skipped. Run it once against the MariaDB container before release.
- The Execution Log lists the undeclared files `ApiRouter`, `ApiHandler`, `Authenticator`, and `RouteFixture`. It omits `ServerEndToEndTest.java`, `UserAdminIntegrationTest.java`, `rest-api-spec.md`, and `CHANGELOG.md`.
- The Execution Log says 365 lines touched; the declared estimate was 420. The diff is 2,158 insertions, mostly tests.
- `ApiHandler.java:14` has a 154-character Javadoc line. Checkstyle passes, but the wrap is inconsistent with the rest of the file.

## Required Rework
None.
