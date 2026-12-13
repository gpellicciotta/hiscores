---
id: T0037
owner: "@codex"
session: codex-20261211-de643b
needs: []
branch: task/T0037-add-the-todos-side-bar-three-dot-view
worktree: .plan/work/T0037-add-the-todos-side-bar-three-dot-view
status: completed
started_at: "2026-12-11T14:15:14Z"
ended_at: "2026-12-11T15:35:06Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 7, duration_s: 3806.9, input: 266431, output: 53072, cache_read: 16010390, cache_write: 44349}
  review: {turns: 2, duration_s: 597.5, input: 319542, output: 26842, cache_read: 6481278, cache_write: 0}
work_duration: 839.9
review_status: approved
review_round: 2
review_requested_at: "2026-12-11T15:16:52Z"
review_session: codex-20261211-99f373
contributors: "@claude, @gemini"
reviewed_by: "@codex"
completion-commit: b444254a3aa4d51a526b372d3fe82e631741cffd
---
# T0037: Add the Todos side bar, three-dot view menu slot, close button, and visitor menu to the web app shell

## Goals
Collapse, rail, and hide the side bar with a toggle as Todos does, with remembered state, resize, and the owner's games under My games.
Add a three-dot view menu slot before the account button, with the glyph added locally, and a shared close button with Escape.
Give visitors the user menu with Settings and Help, and Games in the navigation.
Follow the approved wireframes.
Completion check: `python scripts/devops.py check`
Size estimate: 10 files, 400 lines

### Declared Files
- webapp/src/index.html
- webapp/src/js/shell.js
- webapp/src/js/main.js
- webapp/src/js/view-actions.js
- webapp/src/css/app.css
- webapp/src/service-worker.js
- webapp/tests/unit/shell.test.js
- webapp/tests/e2e/shell.spec.js
- CHANGELOG.md

## Task Execution Steps
- [x] **[Read]**      Read docs/design/ui-review-2026-12-09.md and the Todos sources named in the technical spec.
- [x] **[Implement]** Author failing tests for the new behavior.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Build the side bar, the view menu slot, the close button, and the visitor menu.
- [x] **[Verify]**    Run `python scripts/devops.py check` and screenshot the screens at phone and desktop width, light and dark.
- [x] **[Doc]**       Update CHANGELOG.md and the affected documents.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-09] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-11] **[Decided]**
  Close button sits in the top bar before the account button as in Todos; visitor Settings opens a /settings alias of Account until T0041.

- [2026-12-11] **[Implement]**
  Built the side bar toggle, rail, resize, and owned games, the view menu slot, the top bar close button with Escape, and the visitor menu.
  - Undeclared: help.spec.js and views.spec.js gained a games mock and visitor navigation.
  - New: view-actions.js, img/icons.svg, view-actions.test.js.

- [2026-12-11] **[Decided]**
  Closing returns to the last primary route; Sharing tokens close to their leaderboard. The close button sits in the top bar, not the view header; T0043 settles its final position.

- [2026-12-11] **[Verify]**
  devops.py check passed with 204 unit and 572 web app end-to-end tests; 28 before and after screenshots verified; see validation-proof.md.

- [2026-12-11] **[Implement]**
  Size note: 10 counted files and 1056 lines exceed the large line; the shell pieces share one controller and its tests, so a split would not merge on its own.

- [2026-12-11] **[Verify]**
  Recorded task outcomes.
  - Files touched: 10.
  - Lines touched: 1056.
  - Reopenings: 0.

- [2026-12-11] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-11] **[Review]**
  Round 1 rejected by @gemini: The side bar toggle cycle, resize handle, owned games list, three-dot view menu slot, top bar close button with Escape.
  - Findings: [review-findings-1.md](T0037-add-the-todos-side-bar-three-dot-view/review-findings-1.md).

- [2026-12-11] **[Implement]**
  Addressed round 1 review findings: added sidebar item titles, top-bar label tooltips, brand truncation, and reordered visitor top-bar actions.
  - Undeclared: docs/specs/visual-style-guide.md aligned with T0043.
  - Added e2e tests for rail tooltips and visitor close order.

- [2026-12-11] **[Verify]**
  Re-ran devops.py check after round 1 rework: 204 unit and 580 web app e2e tests passed; captured 6 rework screenshots.
  - Files touched: 10.
  - Lines touched: 1126.
  - Reopenings: 0.

- [2026-12-11] **[Review]**
  Round 2 requested (mode: agent).

- [2026-12-11] **[Verify]**
  Re-ran the full project check successfully; final output is recorded in validation-proof.md.

- [2026-12-11] **[Review]**
  Round 2 approved by @codex: [Decided]** Approved.
  - Findings: [review-findings-2.md](T0037-add-the-todos-side-bar-three-dot-view/review-findings-2.md).

- [2026-12-11] **[Verify]**
  Merged main into the task branch and passed the full project check; output is recorded in validation-proof.md.

- [2026-12-11] **[Complete]**
  Task completed successfully.

