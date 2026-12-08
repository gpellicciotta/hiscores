---
id: T0032
owner: "@claude"
session: claude-20261208-c09668
needs: []
branch: task/T0032-add-the-web-app-help-view-at-help
worktree: .plan/work/T0032-add-the-web-app-help-view-at-help
status: active
started_at: "2026-12-08T22:51:32Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0032: Add the web app Help view at #/help with usage help, the version, and the changelog

## Goals
Implement the Help screen (anchor `help`) as separate cards: how to play and share scores, the sharing link, the recycle bin, and Application info with the version from `GET /api/status`.
Show the release notes from `GET /api/changelog` as a card per release, the newest first, with its status.
Work signed out as well.
Compare with the help views of auth and todos.webapp and deviate only where it makes sense.
Completion check: `python scripts/devops.py check`
Size estimate: 4 files, 300 lines

### Declared Files
- webapp/src/js/views/help.js
- webapp/tests/unit/help.test.js
- webapp/tests/e2e/help.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

## Task Execution Steps
- [ ] **[Read]**      Read the help screen of the wireframes and the Get the Changelog and Get the Status entries of docs/specs/rest-api-spec.md.
- [ ] **[Implement]** Author failing unit and Playwright tests for the behavior in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the view and its routes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and compare the screen with its wireframe at phone and desktop width.
- [ ] **[Doc]**       Update CHANGELOG.md and bump the VERSION of service-worker.js with the new precached files.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
