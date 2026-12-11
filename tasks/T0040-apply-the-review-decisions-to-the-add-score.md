---
id: T0040
owner: "@codex"
session: codex-20261211-0131aa
needs: []
branch: task/T0040-apply-the-review-decisions-to-the-add-score
worktree: .plan/work/T0040-apply-the-review-decisions-to-the-add-score
status: completed
started_at: "2026-12-11T16:49:45Z"
ended_at: "2026-12-11T17:03:31Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 582.3, input: 99810, output: 14585, cache_read: 7671168, cache_write: 0}
  review: {turns: 1, duration_s: 229.5, input: 45279, output: 2086, cache_read: 946944, cache_write: 0}
review_status: approved
review_round: 1
review_requested_at: "2026-12-11T16:59:36Z"
reviewed_by: "@codex"
review_session: codex-20261211-2638a0
work_duration: 582.3
completion-commit: de865a68a35aab72a565ea3e16663f37668d61fc
---
# T0040: Apply the review decisions to the add-score, game editor, and sharing token views

## Goals
Disable submit buttons until required fields are filled, drop the score hint, and lay add-score on one line on wide screens.
In the game editor, mark My games as current, remove the Sharing tokens button, fill Delete game, and show its counts.
In the token manager, fill Revoke all, use the close button, and put Expiry time and Create token on one line.
Completion check: `python scripts/devops.py check`
Size estimate: 10 files, 220 lines

### Declared Files
- webapp/src/js/views/add-score.js
- webapp/src/js/views/game-editor.js
- webapp/src/js/views/token-manager.js
- webapp/src/js/router.js
- webapp/src/js/shell.js
- webapp/src/css/app.css
- webapp/tests/e2e/game-editor.spec.js
- webapp/tests/e2e/token-manager.spec.js
- webapp/tests/e2e/views.spec.js
- CHANGELOG.md

## Task Execution Steps
- [x] **[Read]**      Read docs/design/ui-review-2026-12-09.md and the Todos sources named in the technical spec.
- [x] **[Implement]** Author failing tests for the new behavior.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Apply the changes of R05 to R14.
- [x] **[Verify]**    Run `python scripts/devops.py check` and screenshot the screens at phone and desktop width, light and dark.
- [x] **[Doc]**       Update CHANGELOG.md and the affected documents.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-09] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-11] **[Verify]**
  The new disabled-state tests failed before implementation because both buttons were enabled.

- [2026-12-11] **[Visual]**
  Captured the three views before and after at desktop and phone widths in light and dark themes.
  - Captures: T0040-apply-the-review-decisions-to-the-add-score/.
  - HTTP 200; no console, page, or network errors; no horizontal overflow.

- [2026-12-11] **[Implement]**
  Added an undeclared unit test for score readiness; the reviewed wireframes already document these layouts.

- [2026-12-11] **[Verify]**
  The completion check passed, including 616 web and 64 admin browser tests; database integration tests were skipped.

- [2026-12-11] **[Verify]**
  Recorded task outcomes.
  - Files touched: 8.
  - Lines touched: 98.
  - Reopenings: 0.

- [2026-12-11] **[Visual]**
  See [validation-proof.md](T0040-apply-the-review-decisions-to-the-add-score/validation-proof.md) for before and after screenshot links.

- [2026-12-11] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-11] **[Review]**
  Round 1 approved by @codex: [Decided]** Approved.
  - Findings: [review-findings-1.md](T0040-apply-the-review-decisions-to-the-add-score/review-findings-1.md).

- [2026-12-11] **[Complete]**
  Task completed successfully.

