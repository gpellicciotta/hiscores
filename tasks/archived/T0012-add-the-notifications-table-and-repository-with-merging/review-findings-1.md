---
task: T0012
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T11:02:05Z
reviewed_commit: "0d60e38"
base_commit: "e3aa069"
branch: task/T0012-add-the-notifications-table-and-repository-with-merging
session: claude-20261208-ae0200
session_agent: claude-code
session_created_at: 2026-12-08T10:59:05Z
---
# Review Findings: Task T0012 (Round 1)

## Summary
The work meets both goals: the `notifications` table matches the data model spec, and `NotificationRepository` implements create, list, read, discard, clear-all, per-game merging, and the 100-per-user cap.

Verification I ran myself:
- `python scripts/devops.py test`: Java unit tests (`NotificationMergeTest` 4/4, `SchemaScriptTest`), webapp 6, scripts 25 all pass.
- `./gradlew :server:check -x slowTest` (checkstyle, spotless): BUILD SUCCESSFUL.
- The author's log says the MariaDB integration tests never ran. I started a throwaway MariaDB 13.0.2 (port 33061, datadir in the ignored `server/build`) and ran `./gradlew :server:slowTest --rerun-tasks` with `HISCORES_TEST_DB_JDBC_URL` set. `NotificationRepositoryIntegrationTest` passed 13/13, `HiscoreRepositoryIntegrationTest` 30/30, `MariaDbIntegrationTest` 1/1, 0 skipped.
  - That run covers create, newest-first list, merge (3 scores into "3 new scores on Snake."), no merge across games or after read, the cap deleting the oldest, merging at the cap, read-once, foreign and unknown ids, discard, clear-all, and the user cascade.
- I stopped the database afterward and removed its files.

Code review: each change runs in a transaction that locks the user row, so concurrent adds and prunes serialize. Pruning orders by `creation-time, id`, and the merge key is the unread `score-submitted` row with the same `action-url`. Both are recorded as a decision in the log. The schema matches the spec's columns, enums, sizes, FK cascade, and index.

## Defects
None

## Process Gaps
Non-blocking:
- `python scripts/devops.py check` exits 1 in this worktree. The cause is `README.md:41` MD014 (relative link `PLAN.md` does not resolve), because `PLAN.md` is absent from the worktree. The change touches no Markdown links, and every other stage I ran passes. Re-run `check` in the main checkout after merge to confirm.
- The validation proof records the integration tests as SKIPPED. They pass on a real MariaDB (see Summary), so the proof under-reports. Optionally add this run's evidence.
- `scoreCount` parses the merged count from the message text with `^(\d+) new scores on `. A player named like "5 new scores on" would make a single-score message read as a merged count. This is unlikely, and a separate count column is out of scope.
- `NotificationMergeTest` and the `CHANGELOG.md` entry are not in Declared Files. The log notes the test; the changelog is expected by the Doc step.
- A few lines in `NotificationRepository.java` exceed 120 characters. Checkstyle and spotless pass, so this changes no deliverable.

## Required Rework
None
