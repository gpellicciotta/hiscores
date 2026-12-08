---
id: T0033
owner: "@gemini"
needs: []
branch: task/T0033-add-the-web-app-user-menu-with-account
worktree: .plan/work/T0033-add-the-web-app-user-menu-with-account
status: active
started_at: "2026-12-08T23:09:39Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0033: Add the web app user menu with Account, Recycle bin, Admin Console, and Help, and the notification bell

## Goals
Implement the User menu screen (anchor `user-menu`): a round account button with Account, Recycle bin, Admin Console (admins only, opening `/admin/`), and Help last.
Also show Admin Console at the bottom of the left sidebar for admins, as Auth does and the wireframe shows.
Keep the account button at the right edge of the window: `app--width-content` insets the top bar, so add a local end-padding rule.
Remove Sign out from the menu, and the stray Settings link at the foot of the dashboard.
Add a bell with an unread badge that opens `#/inbox`, refreshed after sign-in and every minute while the page is visible.
Completion check: `python scripts/devops.py check`
Size estimate: 6 files, 360 lines

### Declared Files
- webapp/src/js/shell.js
- webapp/src/js/main.js
- webapp/src/js/views/dashboard.js
- webapp/src/css/app.css
- webapp/tests/unit/shell.test.js
- webapp/tests/e2e/shell.spec.js
- webapp/src/js/main.js
- webapp/src/service-worker.js
- CHANGELOG.md

## Task Execution Steps
- [ ] **[Read]**      Read the user menu screen of the wireframes and the Notifications entries of docs/specs/rest-api-spec.md.
- [ ] **[Implement]** Author failing unit and Playwright tests for the behavior in the technical specification.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Implement the view and its routes until the new tests pass.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and compare the screen with its wireframe at phone and desktop width.
- [ ] **[Doc]**       Update CHANGELOG.md and bump the VERSION of service-worker.js with the new precached files.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
