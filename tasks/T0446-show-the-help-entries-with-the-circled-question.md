---
id: T0446
owner: "@claude"
session: claude-20261213-33a842
needs: []
branch: task/T0446-show-the-help-entries-with-the-circled-question
worktree: .plan/work/T0446-show-the-help-entries-with-the-circled-question
status: active
started_at: "2026-12-13T08:57:21Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0446: Show the Help entries with the circled question mark that Todos uses

## Goals
Show Help in the user menu and the visitor menu with the circled question mark that Todos uses.
See the technical spec for the cause, the glyph, and the tests.

## Task Execution Steps
- [ ] **[Read]**      Read the technical spec and the local glyph code that T0444 added to `shell.js`.
- [ ] **[Implement]** Add the failing e2e test of the technical spec.
- [ ] **[Verify]**    Run the new test and confirm it fails.
- [ ] **[Implement]** Add the glyph to the local sprite and draw the Help entries from it.
- [ ] **[Verify]**    Run all web app tests and take before and after screenshots.
- [ ] **[Doc]**       Update the style guide, the wireframes, and `CHANGELOG.md`.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-13] **[Doc]**
  Companion task file scaffolded at task creation.
