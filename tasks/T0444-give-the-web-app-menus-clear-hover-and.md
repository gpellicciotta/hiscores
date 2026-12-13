---
id: T0444
owner: "@claude"
session: claude-20261213-811205
needs: []
branch: task/T0444-give-the-web-app-menus-clear-hover-and
worktree: .plan/work/T0444-give-the-web-app-menus-clear-hover-and
status: completed
started_at: "2026-12-13T08:32:26Z"
ended_at: "2026-12-13T08:51:19Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 2, duration_s: 995.8, input: 198, output: 59098, cache_read: 14570507, cache_write: 203685}
  review: {turns: 1, duration_s: 84.9, input: 31721, output: 1362, cache_read: 368256, cache_write: 0}
work_duration: 1022.6
review_status: approved
review_round: 1
review_requested_at: "2026-12-13T08:49:48Z"
reviewed_by: "@codex"
review_session: codex-20261213-e8c7f4
completion-commit: 6d75b1d08f34a3deac53c732daa1788ac2b5bb81
---
# T0444: Polish the web app menus, the Admin Console icon, and the Settings card order

## Goals
Make the hover state of menu items as clear as in Todos.
Show links and buttons in the three-dot menus in the same style, without underlines.
Use the shield icon of Auth for the Admin Console entries.
Show the Account card first in Settings and the Danger zone last.
See the technical spec for the causes, values, and tests.

## Task Execution Steps
- [x] **[Read]**      Read the technical spec, `shell.js`, `view-actions.js`, `account.js`, and the vendored `menu.css`.
- [x] **[Implement]** Add the failing unit and e2e tests of the technical spec.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Change the menu styles, the Admin Console icon, and the Settings card order.
- [x] **[Verify]**    Run all web app tests and the design check.
- [x] **[Visual]**    Compare before and after screenshots at 390 and 1280 px, light and dark.
- [x] **[Doc]**       Update the style guide, the wireframes, and `CHANGELOG.md`.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-13] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-13] **[Implement]**
  Added the menu hover token and rules, the Auth shield through localGlyph, and Settings cards in Account, Appearance, Danger zone order.
  - Token test forbids overriding shared roles, so item rules use the token.
  - Danger items use the danger hover color, keeping 4.5:1 on dark.

- [2026-12-13] **[Verify]**
  Unit, lint, design, completion check, and full web app suites pass; evidence is in validation-proof.md.
  - Unit: 243 passed.
  - Completion check: 124 passed.
  - Full suite: 668 passed, 24 review-instance skipped.

- [2026-12-13] **[Visual]**
  Compared before and after shots of both menus and Settings at 390 and 1280 px, light and dark.
  - Links: [validation-proof.md](T0444-give-the-web-app-menus-clear-hover-and/validation-proof.md).

- [2026-12-13] **[Doc]**
  Size note: 13 counted files and 346 lines exceed the 220-line estimate; tests and docs hold most added lines.

- [2026-12-13] **[Verify]**
  Recorded task outcomes.
  - Files touched: 13.
  - Lines touched: 346.
  - Reopenings: 0.

- [2026-12-13] **[Verify]**
  Completion validation found 1 errors; pending fix turn 1 of 2.
  - TF020.

- [2026-12-13] **[Read]**
  Read the technical spec, shell.js, view-actions.js, account.js, the vendored menu.css, and the bright look tokens.

- [2026-12-13] **[Verify]**
  Red phase: the new unit and e2e tests failed for the intended causes before implementation.
  - Unit: 5 failed, 29 passed.
  - Completion check: 32 failed, 92 passed.

- [2026-12-13] **[Doc]**
  Updated the style guide token, glyph, menu, and Settings entries, the wireframes, and CHANGELOG.md.

- [2026-12-13] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-13] **[Review]**
  Round 1 approved by @codex: The changes meet the task goals.
  - Findings: [review-findings-1.md](T0444-give-the-web-app-menus-clear-hover-and/review-findings-1.md).

- [2026-12-13] **[Complete]**
  Task completed successfully.

