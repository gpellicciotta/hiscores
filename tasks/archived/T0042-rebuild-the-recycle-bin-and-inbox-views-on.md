---
id: T0042
owner: "@claude-code"
session: codex-20261211-6a3d8d
needs: []
branch: task/T0042-rebuild-the-recycle-bin-and-inbox-views-on
worktree: .plan/work/T0042-rebuild-the-recycle-bin-and-inbox-views-on
status: completed
started_at: "2026-12-12T12:11:57Z"
ended_at: "2026-12-12T12:29:04Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 3, duration_s: 357.8, input: 66161, output: 8959, cache_read: 3799040, cache_write: 0}
work_duration: 410.3
contributors: "@codex"
size_status: approved
size_estimate: 10 files, 1529 lines
size_approved: 10 files, 1529 lines
size_approved_by: "@gpellicciotta"
size_approved_at: "2026-12-12T11:29:21Z"
review_status: approved
review_round: 2
review_requested_at: "2026-12-12T12:24:39Z"
review_session: antigravity-20261212-dfa65e
reviewed_by: "@gemini"
completion-commit: a3e2829ac5ccdc03f0d1b2789c671721ee269b3e
---
# T0042: Rebuild the Recycle bin and Inbox views on the Todos pattern

## Goals
Recycle bin: find field, type filter, checkboxes, bulk Restore and Delete through the batch routes, days left, and Empty in the three-dot menu with an inline question.
Inbox: sticky selection toolbar, only Open per row, bulk actions through the batch routes, and live refresh.
Both lose their Danger zone and gain the close button.
Follow the approved wireframes.
Completion check: `python scripts/devops.py check`
Size estimate: 8 files, 450 lines

### Declared Files
- webapp/src/js/views/recycle-bin.js
- webapp/src/js/views/inbox.js
- webapp/src/js/api.js
- webapp/src/css/app.css
- webapp/src/service-worker.js
- webapp/tests/e2e/recycle-bin.spec.js
- webapp/tests/e2e/inbox.spec.js
- CHANGELOG.md

## Task Execution Steps
- [x] **[Read]**      Read docs/design/ui-review-2026-12-09.md and the Todos sources named in the technical spec.
- [x] **[Implement]** Author failing tests for the new behavior.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Rebuild both views.
- [x] **[Verify]**    Run `python scripts/devops.py check` and screenshot the screens at phone and desktop width, light and dark.
- [x] **[Doc]**       Update CHANGELOG.md and the affected documents.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-09] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-11] **[Read]**
  Prior turns stopped prematurely without identifying a dependency. Added browser regression tests; installed webapp dependencies for verification.

- [2026-12-11] **[Verify]**
  Desktop browser regressions failed as expected: the bin has no find field, and Inbox sends individual discard requests.

- [2026-12-11] **[Verify]**
  Implementation and visual verification remain incomplete. Committed failing regression tests; no external dependency was identified.

- [2026-12-11] **[Decided]**
  Claude Code took over from Codex; batch routes serve bulk actions, while single-row restore and delete keep their specific routes and error texts.

- [2026-12-11] **[Verify]**
  New unit and browser tests failed before the rebuild: 24 unit and 21 desktop browser failures.

- [2026-12-11] **[Implement]**
  Rebuilt both views on the Todos pattern; the API client splits batches above 200 items.
  - Undeclared file: webapp/src/js/views/help.js, one help sentence.
  - Undeclared files: two unit test files.

- [2026-12-11] **[Verify]**
  Both browser specs passed in four projects, and screenshots were captured at phone and desktop width.
  - Background check: python scripts/devops.py check, task bmffe3qjv.

- [2026-12-11] **[Visual]**
  Captured before and after screenshots of both views in four projects; the companion screenshots folder holds all 24.
  - [Bin before](T0042-rebuild-the-recycle-bin-and-inbox-views-on/screenshots/before-bin-desktop-light.png), [Bin after](T0042-rebuild-the-recycle-bin-and-inbox-views-on/screenshots/after-bin-desktop-light.png).
  - [Bin selected](T0042-rebuild-the-recycle-bin-and-inbox-views-on/screenshots/after-bin-selected-desktop-dark.png), [Empty question](T0042-rebuild-the-recycle-bin-and-inbox-views-on/screenshots/after-bin-empty-question-mobile-light.png).
  - [Inbox before](T0042-rebuild-the-recycle-bin-and-inbox-views-on/screenshots/before-inbox-desktop-light.png), [Inbox after](T0042-rebuild-the-recycle-bin-and-inbox-views-on/screenshots/after-inbox-desktop-light.png).
  - [Bin phone](T0042-rebuild-the-recycle-bin-and-inbox-views-on/screenshots/after-bin-mobile-dark.png), [Inbox phone](T0042-rebuild-the-recycle-bin-and-inbox-views-on/screenshots/after-inbox-mobile-dark.png).

- [2026-12-11] **[Verify]**
  Size note: measured 10 counted files and 1529 lines, above the large line; the bin rewrite and test rewrites dominate, so human size approval is needed.

- [2026-12-11] **[Verify]**
  Completion check stopped at three pre-existing script test failures, also on main; its remaining steps passed separately.
  - Web app: 233 unit, 636 browser tests passed.
  - Admin: 38 unit, 64 browser tests; Gradle build passed.
  - Follow-up T0441 tracks the script test failures.

- [2026-12-11] **[Doc]**
  Added two CHANGELOG lines and updated the Help sentence on permanent deletion; the style guide already described both views.

- [2026-12-11] **[Size]**
  Size approval requested for 10 files, 1529 lines.

- [2026-12-12] **[Size]**
  Size approved by @gpellicciotta for 10 files, 1529 lines.

- [2026-12-12] **[Size]**
  Size approved by @gpellicciotta for 10 files, 1529 lines.

- [2026-12-12] **[Verify]**
  Recorded task outcomes.
  - Files touched: 10.
  - Lines touched: 1529.
  - Reopenings: 0.

- [2026-12-12] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-12] **[Review]**
  Started the agent review with completion on approval: plan agents review T0042 --complete --yes, PID 18584, reviewer session antigravity-20261212-04b3b6.

- [2026-12-12] **[Review]**
  Round 1 rejected by @gemini: Both views match the Todos patterns, wireframes, and batch API routes, and all relevant linters, unit tests, and 156 Playwright.
  - Findings: [review-findings-1.md](T0042-rebuild-the-recycle-bin-and-inbox-views-on/review-findings-1.md).

- [2026-12-12] **[Implement]**
  Fixed review round 1: the row question fits phones and hides Restore, row controllers are destroyed on redraw, and the inbox refresh waits for a successful load.
  - Commit 9ec12da; two new e2e regressions.

- [2026-12-12] **[Visual]**
  Row question screenshots at 390 and 1440 px, before and after, linked in validation-proof.md.

- [2026-12-12] **[Verify]**
  Size note: rework brings the task to 10 counted files and 1589 lines, within the approved overrun.
  - Files touched: 10.
  - Lines touched: 1589.
  - Reopenings: 0.

- [2026-12-12] **[Review]**
  Round 2 requested (mode: agent).

- [2026-12-12] **[Review]**
  Started review round 2: plan agents review T0042 --complete --yes, PID 13036, reviewer session antigravity-20261212-dfa65e.

- [2026-12-12] **[Review]**
  Round 2 approved by @gemini: Approved.
  - Findings: [review-findings-2.md](T0042-rebuild-the-recycle-bin-and-inbox-views-on/review-findings-2.md).

- [2026-12-12] **[Complete]**
  Task completed successfully.

