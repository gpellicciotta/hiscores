---
id: T0027
owner: "@claude"
session: claude-20261208-12e4b5
needs: []
branch: task/T0027-add-the-web-app-account-view-at-account
worktree: .plan/work/T0027-add-the-web-app-account-view-at-account
status: completed
started_at: "2026-12-08T20:35:56Z"
ended_at: "2026-12-08T20:58:39Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 1026.1, input: 110, output: 31065, cache_read: 6020615, cache_write: 130367}
  review: {turns: 1, duration_s: 298.1, input: 16, output: 2847, cache_read: 329951, cache_write: 37612}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T20:53:27Z"
reviewed_by: "@claude"
review_session: claude-20261208-b5eb90
work_duration: 1361.1
completion-commit: 020d2803c77a3979e7f6f9f83b83cd76bf621759
---
# T0027: Add the web app Account view at #/account with profile, appearance, session, and danger zone cards

## Goals
Implement the Account screen of docs/design/ui-wireframes.html (anchor `account`) as `#/account`, replacing the theme-only `#/settings` view and its route.
Show separate cards with a gap: Profile (name, email, editable time zone saved with `PUT /api/users/me`), Appearance (theme), Session (Sign out, the only place in the web app), and Danger zone.
The Danger zone marks the account for deletion with a confirmation and shows the 30-day recovery notice with Undo (`delete` and `undo-delete`), as the REST specification defines.
Compare with the Account views of auth and todos.webapp; deviate only where it makes sense and list deviations in the visual style guide.
Completion check: `python scripts/devops.py check`
Size estimate: 5 files, 380 lines

### Declared Files
- webapp/src/js/views/account.js
- webapp/src/js/views/settings.js
- webapp/src/js/views/dashboard.js
- webapp/tests/unit/account.test.js
- webapp/tests/e2e/account.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

## Task Execution Steps
- [x] **[Read]**      Read the account screen of the wireframes and the Users entries of docs/specs/rest-api-spec.md.
- [x] **[Implement]** Author failing unit and Playwright tests for the behavior in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the view and its routes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and compare the screen with its wireframe at phone and desktop width.
- [x] **[Doc]**       Update CHANGELOG.md and bump the VERSION of service-worker.js with the new precached files.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Implement]**
  Size note: 9 modified files and 116 lines exceed the 8-file line because shell.js, app.css, the style guide, and the gallery needed small changes beside the declared files.

- [2026-12-08] **[Verify]**
  Recorded verification in validation-proof.md.
  - devops check exit 0; Playwright 184 passed.
  - Files touched: 9.
  - Lines touched: 116.
  - Reopenings: 0.

- [2026-12-08] **[Implement]**
  Added account.js and the #/account route, removed #/settings, moved Sign out to the Session card, and linked the account menu to Account.
  - Decided: visitors see a sign-in notice; the theme test is signed-in.

- [2026-12-08] **[Read]**
  Read the account wireframe and the Users entries of the REST specification.

- [2026-12-08] **[Implement]**
  Authored unit and Playwright tests for the account view before the implementation.

- [2026-12-08] **[Verify]**
  Confirmed the new unit and Playwright tests failed before the implementation.
  - 10 Playwright tests failed; unit module missing.

- [2026-12-08] **[Doc]**
  Updated CHANGELOG.md, the style guide, the gallery, and bumped the service worker VERSION to 5.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @claude: The work meets every goal.
  - Findings: [review-findings-1.md](T0027-add-the-web-app-account-view-at-account/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

