---
id: T0039
owner: "@codex"
session: codex-20261211-bfce71
needs: []
branch: task/T0039-move-the-leaderboard-actions-into-the-three-dot
worktree: .plan/work/T0039-move-the-leaderboard-actions-into-the-three-dot
status: completed
started_at: "2026-12-11T16:30:03Z"
ended_at: "2026-12-11T16:49:23Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 2, duration_s: 852.6, input: 117508, output: 18624, cache_read: 12179584, cache_write: 0}
  review: {turns: 2, duration_s: 266.7, input: 49162, output: 2981, cache_read: 760192, cache_write: 0}
review_status: approved
review_round: 2
review_requested_at: "2026-12-11T16:48:38Z"
review_session: codex-20261211-c47611
work_duration: 1159.5
reviewed_by: "@codex"
completion-commit: 0ea6f4caa66fb4f6edc06575a97cf5615f8c2549
---
# T0039: Move the leaderboard actions into the three-dot menu and add per-score delete with Undo

## Goals
Put Edit game, Sharing tokens, Add score, and Show top N in the three-dot menu, each only for those allowed.
Keep years in dates.
Show a delete button per score to administrators and on your own score; deleting offers Undo in a toast.
Follow the approved wireframes.
Completion check: `python scripts/devops.py check`
Size estimate: 5 files, 200 lines

### Declared Files
- webapp/src/js/views/leaderboard.js
- webapp/src/js/api.js
- webapp/src/css/app.css
- webapp/tests/e2e/views.spec.js
- CHANGELOG.md

## Task Execution Steps
- [x] **[Read]**      Read docs/design/ui-review-2026-12-09.md and the Todos sources named in the technical spec.
- [x] **[Implement]** Author failing tests for the new behavior.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Build the menu and the delete action.
- [x] **[Verify]**    Run `python scripts/devops.py check` and screenshot the screens at phone and desktop width, light and dark.
- [x] **[Doc]**       Update CHANGELOG.md and the affected documents.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-09] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-11] **[Verify]**
  Permission and delete tests failed before implementation; browser scenarios passed across four configurations.

- [2026-12-11] **[Verify]**
  Captured before and after screenshots at phone and desktop widths in both themes; browser diagnostics reported no errors.

- [2026-12-11] **[Verify]**
  Ran python scripts/devops.py check; its Playwright child used PID 25076. The command remains in progress.

- [2026-12-11] **[Verify]**
  The required check passed; database-backed repository integration tests were skipped. Evidence and screenshots are in validation-proof.md.

- [2026-12-11] **[Read]**
  Read the approved review and the Todos menu and Undo implementations.

- [2026-12-11] **[Implement]**
  Added role-sensitive actions, score deletion confirmation, and Undo restoration.

- [2026-12-11] **[Doc]**
  Updated the changelog and visual style guide.

- [2026-12-11] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-11] **[Review]**
  Round 1 rejected by @codex: [Decided]** Rejected: Undo can overwrite a subsequent leaderboard size selection.
  - Findings: [review-findings-1.md](T0039-move-the-leaderboard-actions-into-the-three-dot/review-findings-1.md).

- [2026-12-11] **[Implement]**
  Fixed stale size reloads after deletion and Undo; added regression scenarios for both races.

- [2026-12-11] **[Verify]**
  Regression failed before the fix and passed in four browser configurations. The full check runs with Playwright PID 23176.

- [2026-12-11] **[Verify]**
  The full check passed after rework; server tests were up to date from the previous run.

- [2026-12-11] **[Review]**
  Round 2 requested (mode: agent).

- [2026-12-11] **[Review]**
  Round 2 approved by @codex: [Decided]** Approved.
  - Findings: [review-findings-2.md](T0039-move-the-leaderboard-actions-into-the-three-dot/review-findings-2.md).

- [2026-12-11] **[Complete]**
  Task completed successfully.

