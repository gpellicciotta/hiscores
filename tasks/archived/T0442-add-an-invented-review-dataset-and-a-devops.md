---
id: T0442
owner: "@codex"
session: codex-20261212-0874b3
needs: []
branch: task/T0442-add-an-invented-review-dataset-and-a-devops
worktree: .plan/work/T0442-add-an-invented-review-dataset-and-a-devops
status: completed
started_at: "2026-12-12T12:08:12Z"
ended_at: "2026-12-12T14:47:43Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 4, duration_s: 2114.2, input: 74812, output: 120415, cache_read: 30838472, cache_write: 273841}
  review: {turns: 2, duration_s: 466.6, input: 45647, output: 12348, cache_read: 2055577, cache_write: 62509}
work_duration: 11765.4
review_status: approved
review_round: 2
review_requested_at: "2026-12-12T14:40:48Z"
review_session: claude-20261212-7ea8e9
contributors: "@claude"
reviewed_by: "@claude"
completion-commit: 156fee39717af44ccd863bda4892e625ddd749d4
---
# T0442: Add an invented review dataset and a devops review command that starts a local instance preloaded with it

## Goals
Add an invented, anonymized review dataset of users, games, scores, recycle bin entries, notifications, and sharing tokens.
Add `python scripts/devops.py review start|stop`, which serves the app on its own port and database and reloads the dataset at every start.
The review instance signs its reviewer in without Auth, so every signed-in view shows data at once.
Production and the normal dev server never load the dataset or offer the review sign-in.
Combined task: the dataset, its loader, the review sign-in, and the command only make sense together and cannot merge separately.
See the technical spec for the design, tests, and files; it mirrors todos.webapp T0452.

## Task Execution Steps
- [x] **[Read]**      Read the technical spec, the data model, `local_services.py`, `devops.py`, `ServerConfig.java`, `WebAppHandler.java`, and `auth.js`.
- [x] **[Implement]** Add failing pytest, JUnit, unit, and e2e tests for the dataset, loader, review sign-in, and command.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Write the dataset, the date-shifting loader, the server review option, the SPA hook, and the command.
- [x] **[Verify]**    Start a review instance, check it at 390 and 1280 px with screenshots, and run all tests.
- [x] **[Doc]**       Update `docs/devops.md`, `docs/specs/rest-api-spec.md`, and `CHANGELOG.md`.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-12] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-12] **[Decided]**
  Did not start work: task is suspended with reason 'specification being written; do not start yet'. Awaiting the specification before implementation.

- [2026-12-12] **[Doc]**
  Specified from the owner's 2026-12-12 request for the hiscores equivalent of todos.webapp T0452.

- [2026-12-12] **[Implement]**
  Added the dataset, loader, review option, web app sign-in, and devops review command; red phase failed in all three suites first.
  - Undeclared file: HiscoresServer.java passes the token and masks it.
  - Undeclared file: docs/specs/rest-api-spec.md documents the review route.

- [2026-12-12] **[Verify]**
  Docker is missing, so a harness ran the real start_review against a throwaway portable MariaDB; the e2e spec passed at 390 and 1280 px.
  - A restart restored the dataset; the dev server served 404 and no meta.
  - docker exec command lines are covered by unit tests only.

- [2026-12-12] **[Implement]**
  Size note: 12 counted files and 767 lines exceed the typical line and the 10-file estimate; the combined task stays below the large line.

- [2026-12-12] **[Visual]**
  Captured before and after screenshots at 390 and 1280 px; see [validation-proof.md](T0442-add-an-invented-review-dataset-and-a-devops/validation-proof.md#screenshots).

- [2026-12-12] **[Verify]**
  Recorded task outcomes; full devops check passed with exit code 0.
  - Files touched: 12.
  - Lines touched: 767.
  - Reopenings: 0.

- [2026-12-12] **[Visual]**
  Before: the empty signed-out dev server; after: the signed-in review instance.
  - Before: [390](T0442-add-an-invented-review-dataset-and-a-devops/before-dev-server-signed-out-390.png), [1280](T0442-add-an-invented-review-dataset-and-a-devops/before-dev-server-signed-out-1280.png).
  - After: [games](T0442-add-an-invented-review-dataset-and-a-devops/after-review-games-390.png), [games wide](T0442-add-an-invented-review-dataset-and-a-devops/after-review-games-1280.png), [bin](T0442-add-an-invented-review-dataset-and-a-devops/after-review-recycle-bin-390.png).
  - After: [admin users](T0442-add-an-invented-review-dataset-and-a-devops/after-review-admin-users-1280.png), [inbox](T0442-add-an-invented-review-dataset-and-a-devops/after-review-inbox-1280.png).

- [2026-12-12] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-12] **[Review]**
  Round 1 rejected by @codex: [Decided]** Reject: signing out revokes the shared review token, preventing subsequent reviewers from signing in until restart.
  - Findings: [review-findings-1.md](T0442-add-an-invented-review-dataset-and-a-devops/review-findings-1.md).

- [2026-12-12] **[Verify]**
  Started portable MariaDB for review regression verification.
  - Command: mariadbd.exe --console --datadir=output/mariadb/data --port=33062.
  - PID: 21264.

- [2026-12-12] **[Verify]**
  Started the review regression harness.
  - Command: python review-harness.py . output/mariadb/mariadb-11.8.10-winx64/bin output/review-root.txt.
  - Review server PID: 33132.

- [2026-12-12] **[Verify]**
  Review sign-out regression passed against portable MariaDB and the full devops check passed.
  - Docker unavailable; container integration remains unverified.
  - Database-dependent Java integration tests skipped without configured database.

- [2026-12-12] **[Review]**
  Round 2 requested (mode: agent).

- [2026-12-12] **[Review]**
  Round 2 approved by @claude: [Decided]** Approve: commit `0d9d8bb` resolves the round 1 blocking defect, and the rework introduces no blocking defects.
  - Findings: [review-findings-2.md](T0442-add-an-invented-review-dataset-and-a-devops/review-findings-2.md).

- [2026-12-12] **[Complete]**
  Task completed successfully.

