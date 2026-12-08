---
id: T0033
owner: "@gemini"
session: antigravity-20261209-1d74d3
needs: []
branch: task/T0033-add-the-web-app-user-menu-with-account
worktree: .plan/work/T0033-add-the-web-app-user-menu-with-account
status: active
started_at: "2026-12-08T23:09:39Z"
ended_at: —
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 1083.7, input: 416046, output: 53086, cache_read: 18032847}
review_status: pending
review_round: 1
review_requested_at: "2026-12-08T23:27:54Z"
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
- [x] **[Read]**      Read the user menu screen of the wireframes and the Notifications entries of docs/specs/rest-api-spec.md.
- [x] **[Implement]** Author failing unit and Playwright tests for the behavior in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the view and its routes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and compare the screen with its wireframe at phone and desktop width.
- [x] **[Doc]**       Update CHANGELOG.md and bump the VERSION of service-worker.js with the new precached files.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-09] **[Implement]**
  Implemented the user menu, admin-only sidebar link, right-aligned top bar, and polling notification bell.
  - Undeclared edits: inbox.js, help.spec.js, visual-style-guide.md.
  - Bumped service-worker VERSION to 11 and updated CHANGELOG.md.

- [2026-12-09] **[Visual]**
  Compared phone and desktop captures against wireframe-user-menu.png in light and dark themes.
  - Before: [before-desktop-light.png](T0033-add-the-web-app-user-menu-with-account/before-desktop-light.png), [before-phone-light.png](T0033-add-the-web-app-user-menu-with-account/before-phone-light.png).
  - After: [after-desktop-light.png](T0033-add-the-web-app-user-menu-with-account/after-desktop-light.png), [after-phone-light.png](T0033-add-the-web-app-user-menu-with-account/after-phone-light.png).
  - Dark: [after-desktop-dark.png](T0033-add-the-web-app-user-menu-with-account/after-desktop-dark.png), [after-phone-dark.png](T0033-add-the-web-app-user-menu-with-account/after-phone-dark.png).

- [2026-12-09] **[Verify]**
  Full devops check passed after red-phase proof; recorded task outcomes.
  - Files touched: 7.
  - Lines touched: 250.
  - Reopenings: 0.

- [2026-12-09] **[Read]**
  Reviewed the user-menu wireframe screen and Notifications API specification.

- [2026-12-09] **[Doc]**
  Updated CHANGELOG.md, visual-style-guide.md, and bumped service-worker.js VERSION to 11.

- [2026-12-09] **[Review]**
  Round 1 requested (mode: agent).

