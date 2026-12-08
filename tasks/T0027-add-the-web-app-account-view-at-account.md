---
id: T0027
owner: "@claude"
needs: []
branch: task/T0027-add-the-web-app-account-view-at-account
worktree: .plan/work/T0027-add-the-web-app-account-view-at-account
status: active
started_at: "2026-12-08T20:35:56Z"
ended_at: —
review: agent
preview: none
protocol: standard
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
- [ ] **[Read]**      Read the account screen of the wireframes and the Users entries of docs/specs/rest-api-spec.md.
- [ ] **[Implement]** Author failing unit and Playwright tests for the behavior in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the view and its routes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and compare the screen with its wireframe at phone and desktop width.
- [ ] **[Doc]**       Update CHANGELOG.md and bump the VERSION of service-worker.js with the new precached files.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
