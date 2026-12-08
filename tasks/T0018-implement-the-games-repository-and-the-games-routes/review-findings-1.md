---
task: T0018
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T13:46:35Z
reviewed_commit: "c49633e"
base_commit: "b0a9291"
branch: task/T0018-implement-the-games-repository-and-the-games-routes
session: claude-20261208-a7f4c6
session_agent: claude-code
session_created_at: 2026-12-08T13:45:30Z
---
# Review Findings: Task T0018 (Round 1)

## Summary
The work meets every goal. `GameRepository` and `GameRoutes` cover list, create, get, update, `delete`, `undo-delete`, and permanent delete as the REST specification defines.
- The `revision` is a strong `ETag` on single-game answers. A stale `If-Match` returns `412 stale-revision` with the current game and changes nothing. The check locks the row with `SELECT ... FOR UPDATE`, so it holds under concurrent writes.
- A taken name returns `409 duplicate-game-name`, taken from MariaDB error 1062.
- The list is name-ordered with `q`, `owner-id` (including `me`), and keyset paging. `LIKE` wildcards in `q` are escaped.
- A lowered `score-count` prunes in the update transaction, through `HiscoreRepository.prune`, which is now package-visible.
- An admin who removes another user's game, soft or permanent, creates a `game-removed` notification. Failures of the notification only get logged.
- Roles are enforced. A game in the recycle bin answers 404 to everyone but its owner and admins.
- `CHANGELOG.md`, `rest-api-spec.md`, and `data-model-spec.md` were updated, and `ServerEndToEndTest` has the new routes.

Verification I ran in the worktree:
- `./gradlew :server:test :server:spotlessCheck --offline --rerun-tasks` exited 0. All 33 `GameRoutesTest` cases passed, with no failures anywhere.
- I reviewed `GameRepositoryIntegrationTest` (13 cases) for coverage: stale revision, duplicate names including deleted games, pruning, paging, and permanent delete with scores and add-score tokens.
- I could not rerun that slow suite: no Docker or MariaDB is available in my environment. I rely on the Execution Log and `validation-proof.md`, which record a green run against a private MariaDB.

## Defects
None.

## Process Gaps
- Non-blocking: `python scripts/devops.py check` fails in this worktree with `README.md:41 MD014` because `PLAN.md` is git-ignored and absent from the worktree. The proof file documents this as an environment gap and not a code defect. The Java tests and spotless checks pass.
- Non-blocking: in `validation-proof.md`, `slowTest` shows `UP-TO-DATE` in the final `check` run. The DB-backed evidence is the separate run on the temporary MariaDB, which the proof states openly.
- Non-blocking: the `GameRoutes` Javadoc reads "deletes a game for good and, when the game is not their own, tells its owner". This is accurate, but a reader could take it to mean an admin may delete their own game softly without a notification. That is the actual behavior, and the REST specification states it.

## Required Rework
None.
