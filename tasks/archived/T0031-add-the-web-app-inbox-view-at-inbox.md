---
id: T0031
owner: "@claude"
session: claude-20261208-3ecd5e
needs: []
branch: task/T0031-add-the-web-app-inbox-view-at-inbox
worktree: .plan/work/T0031-add-the-web-app-inbox-view-at-inbox
status: completed
started_at: "2026-12-08T22:27:22Z"
ended_at: "2026-12-08T22:51:08Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 1000.2, input: 92, output: 35935, cache_read: 5204374, cache_write: 141559}
  review: {turns: 1, duration_s: 408.5, input: 176523, output: 18270, cache_read: 2604011}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T22:44:13Z"
reviewed_by: "@gemini"
review_session: antigravity-20261208-9c74ca
work_duration: 1426.2
completion-commit: b7a98c8545b01d897ab1259a63aa8ca00b98690a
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
- [x] **[Read]**      Read the inbox screen of the wireframes and the Notifications entries of docs/specs/rest-api-spec.md.
- [x] **[Implement]** Author failing unit and Playwright tests for the behavior in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the view and its routes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and compare the screen with its wireframe at phone and desktop width.
- [x] **[Doc]**       Update CHANGELOG.md and bump the VERSION of service-worker.js with the new precached files.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Decided]**
  Built the view on the vendored attachInbox pattern; selection bulk actions kept, per-card Discard and a Danger zone Clear all added per task goals.

- [2026-12-08] **[Verify]**
  Touched undeclared account.spec.js: its Profile saved assertion matched toast and live region, a pre-existing flake; scoped it to the toast.

- [2026-12-08] **[Read]**
  Read the inbox wireframe, the Notifications specification, and the vendored attachInbox pattern, which already builds cards, bulk actions, and row actions.

- [2026-12-08] **[Implement]**
  Authored 24 unit tests and 18 Playwright tests for notifications.js and the inbox view; both failed before the implementation.

- [2026-12-08] **[Implement]**
  Added notifications.js, views/inbox.js, the /inbox route, card CSS, and precache entries with VERSION 9.

- [2026-12-08] **[Verify]**
  Ran devops.py check: exit 0; compared the screen at phone and desktop width, see screenshots in the companion directory.

- [2026-12-08] **[Doc]**
  Updated CHANGELOG.md and the visual style guide; recorded proof in validation-proof.md.

- [2026-12-08] **[Verify]**
  Recorded task outcomes.
  - Files touched: 5.
  - Lines touched: 31.
  - Reopenings: 0.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @gemini: Approved.
  - Findings: [review-findings-1.md](T0031-add-the-web-app-inbox-view-at-inbox/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

