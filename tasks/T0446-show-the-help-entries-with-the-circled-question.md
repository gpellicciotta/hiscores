---
id: T0446
owner: "@claude"
session: claude-20261213-33a842
needs: []
branch: task/T0446-show-the-help-entries-with-the-circled-question
worktree: .plan/work/T0446-show-the-help-entries-with-the-circled-question
status: completed
started_at: "2026-12-13T08:57:21Z"
ended_at: "2026-12-13T09:08:19Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 2, duration_s: 531.4, input: 74, output: 15480, cache_read: 2579793, cache_write: 78088}
  review: {turns: 1, duration_s: 77.3, input: 20946, output: 1239, cache_read: 307200, cache_write: 0}
work_duration: 547.6
review_status: approved
review_round: 1
review_requested_at: "2026-12-13T09:06:54Z"
reviewed_by: "@codex"
review_session: codex-20261213-03ceb1
completion-commit: 44096c7b65143e26eac156feb28c0419cf95ddc1
---
# T0446: Show the Help entries with the circled question mark that Todos uses

## Goals
Show Help in the user menu and the visitor menu with the circled question mark that Todos uses.
See the technical spec for the cause, the glyph, and the tests.

## Task Execution Steps
- [x] **[Read]**      Read the technical spec and the local glyph code that T0444 added to `shell.js`.
- [x] **[Implement]** Add the failing e2e test of the technical spec.
- [x] **[Verify]**    Run the new test and confirm it fails.
- [x] **[Implement]** Add the glyph to the local sprite and draw the Help entries from it.
- [x] **[Verify]**    Run all web app tests and take before and after screenshots.
- [x] **[Doc]**       Update the style guide, the wireframes, and `CHANGELOG.md`.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-13] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-13] **[Implement]**
  Added the circled icon-help glyph to the local sprite and drew both Help entries from it through LOCAL_ICONS.

- [2026-12-13] **[Verify]**
  All web app tests and lint passed; proof in validation-proof.md.
  - Before: [user 390](T0446-show-the-help-entries-with-the-circled-question/before-user-menu-390.png), [visitor 1280](T0446-show-the-help-entries-with-the-circled-question/before-visitor-menu-1280.png).
  - After: [user 390](T0446-show-the-help-entries-with-the-circled-question/after-user-menu-390.png), [visitor 1280](T0446-show-the-help-entries-with-the-circled-question/after-visitor-menu-1280.png).

- [2026-12-13] **[Doc]**
  Corrected the wireframe help glyph, noted the local glyph in the style guide, and added a FrontEnd changelog entry.

- [2026-12-13] **[Verify]**
  Recorded task outcomes.
  - Files touched: 6.
  - Lines touched: 41.
  - Reopenings: 0.

- [2026-12-13] **[Verify]**
  Completion validation found 1 errors; pending fix turn 1 of 2.
  - TF020.

- [2026-12-13] **[Read]**
  Read the technical spec and the LOCAL_ICONS and localGlyph code that T0444 added to shell.js and view-actions.js.

- [2026-12-13] **[Verify]**
  The new shell.spec.js test failed on all four projects, receiving the bright look sprite for Help.

- [2026-12-13] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-13] **[Review]**
  Round 1 approved by @codex: Approved.
  - Findings: [review-findings-1.md](T0446-show-the-help-entries-with-the-circled-question/review-findings-1.md).

- [2026-12-13] **[Complete]**
  Task completed successfully.

