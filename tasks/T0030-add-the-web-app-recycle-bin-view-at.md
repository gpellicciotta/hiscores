---
id: T0030
owner: "@claude"
needs: []
branch: task/T0030-add-the-web-app-recycle-bin-view-at
worktree: .plan/work/T0030-add-the-web-app-recycle-bin-view-at
status: active
started_at: "2026-12-08T22:04:36Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0030: Add the web app Recycle bin view at #/bin to restore or delete games and scores for good

## Goals
Implement the Recycle bin screen (anchor `recycle-bin`): list deleted games and scores with their `purge-time`, as rows whose second line starts at the same position as the first.
Restore a game with `undo-delete` and a score with `POST .../restore`; report `409 does-not-place` in a toast and keep the row.
Delete one item for good, or empty the bin in a Danger zone card, each with a confirmation.
Show an empty state. Compare with the recycle views of todos.webapp and deviate only where it makes sense.
Completion check: `python scripts/devops.py check`
Size estimate: 5 files, 380 lines

### Declared Files
- webapp/src/js/views/recycle-bin.js
- webapp/tests/unit/recycle-bin.test.js
- webapp/tests/e2e/recycle-bin.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

## Task Execution Steps
- [ ] **[Read]**      Read the recycle bin screen of the wireframes and the Recycle Bin entries of docs/specs/rest-api-spec.md.
- [ ] **[Implement]** Author failing unit and Playwright tests for the behavior in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the view and its routes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and compare the screen with its wireframe at phone and desktop width.
- [ ] **[Doc]**       Update CHANGELOG.md and bump the VERSION of service-worker.js with the new precached files.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
