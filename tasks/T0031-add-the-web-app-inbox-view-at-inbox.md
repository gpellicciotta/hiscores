---
id: T0031
owner: "@claude"
needs: []
branch: task/T0031-add-the-web-app-inbox-view-at-inbox
worktree: .plan/work/T0031-add-the-web-app-inbox-view-at-inbox
status: active
started_at: "2026-12-08T22:27:22Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0031: Add the web app Inbox view at #/inbox to read, discard, and clear notifications

## Goals
Implement the Inbox screen (anchor `inbox`): each notification is a card with a gap between cards, showing its title, message, time, and an unread mark.
Opening a notification marks it read with `POST /api/notifications/{id}/read` and follows its `action-url`; Discard removes one, and Clear all sits in a Danger zone.
Export an unread-count helper for the bell of the shell task.
Compare with the inbox of todos.webapp and deviate only where it makes sense.
Completion check: `python scripts/devops.py check`
Size estimate: 5 files, 340 lines

### Declared Files
- webapp/src/js/views/inbox.js
- webapp/src/js/notifications.js
- webapp/tests/unit/notifications.test.js
- webapp/tests/e2e/inbox.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

## Task Execution Steps
- [ ] **[Read]**      Read the inbox screen of the wireframes and the Notifications entries of docs/specs/rest-api-spec.md.
- [ ] **[Implement]** Author failing unit and Playwright tests for the behavior in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the view and its routes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and compare the screen with its wireframe at phone and desktop width.
- [ ] **[Doc]**       Update CHANGELOG.md and bump the VERSION of service-worker.js with the new precached files.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
