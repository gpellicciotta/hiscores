---
id: T0034
owner: "@gemini"
session: antigravity-20261209-60ecd7
needs: []
branch: task/T0034-use-the-support-webapp-hiscores-app-icons-favicons
worktree: .plan/work/T0034-use-the-support-webapp-hiscores-app-icons-favicons
status: completed
started_at: "2026-12-08T23:32:42Z"
ended_at: "2026-12-08T23:53:30Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 953.6, input: 319264, output: 59462, cache_read: 14119904}
  review: {turns: 1, duration_s: 276.5, input: 102008, output: 12434, cache_read: 1460390}
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T23:48:47Z"
reviewed_by: "@gemini"
review_session: antigravity-20261209-0f873b
work_duration: 1247.2
completion-commit: bafadeba3114afc7339a909179413488082c71a0
---
# T0034: Use the support.webapp Hiscores app icons: favicons, logo, install icons, and manifest in the web app and Admin Console

## Goals
Copy the Hiscores icons from `support.webapp/src/img/app-icons/` once, as docs/specs/app-icons.md of support.webapp says, and replace `img/app-icon.svg` in the web app and the Admin Console.
Favicon: the `blue-flat` ICO as `favicon.ico` plus the SVG. In-app logo: the `blue-flat` SVG before the brand name, 32 px, as Auth does.
Apple touch icon, and the manifest icons (192, 512 and maskable 192, 512): the `blue-dimensional` files under `img/install/`.
Add a `theme-color`, list the new files in `service-worker.js`, and show the logo in the wireframes.
Register `https://hiscores.pellicciotta.com/img/hiscores-icon-256.png` as the logo URL in docs/devops.md.
Completion check: `python scripts/devops.py check`
Size estimate: 14 files, 120 lines

### Declared Files
- webapp/src/index.html
- webapp/src/manifest.webmanifest
- webapp/src/service-worker.js
- webapp/src/css/app.css
- admin/index.html
- docs/design/ui-wireframes.html
- docs/specs/visual-style-guide.md
- docs/devops.md
- CHANGELOG.md
- webapp/src/img/hiscores-icon.svg
- webapp/src/img/favicon.ico
- webapp/src/img/install/hiscores-apple-touch-icon.png
- webapp/tests/unit/precache.test.js
- webapp/tests/e2e/icons.spec.js

## Task Execution Steps
- [x] **[Read]**      Read docs/specs/app-icons.md of support.webapp and how auth and todos.webapp wire their icons.
- [x] **[Implement]** Author failing tests for the favicon, logo, manifest icons, and precache list.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Copy the icons, wire up both apps and the wireframes, and remove app-icon.svg.
- [x] **[Verify]**    Run `python scripts/devops.py check` and screenshot both apps and the wireframes in light and dark themes.
- [x] **[Doc]**       Update CHANGELOG.md, the visual style guide, and docs/devops.md.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-09] **[Read]**
  Reviewed support.webapp app-icons spec, auth and todos.webapp icon wiring, and Hiscores web app, Admin Console, and wireframes.

- [2026-12-09] **[Verify]**
  Confirmed red-phase failures for new icon unit and browser tests.
  - webapp precache.test.js: 4 failed.
  - webapp icons.spec.js: 2 failed.
  - admin page.test.js: 1 failed.

- [2026-12-09] **[Implement]**
  Copied v0.6.0 Hiscores icons, wired both apps, static servers, and wireframes, and removed app-icon.svg.
  - Undeclared files: offline.html, visual-style-gallery.html, serve.mjs (both), page.test.js, serve.test.js, WebAppHandler.java, ServerEndToEndTest.java.
  - Size note: all icon links and MIME handlers must update together when removing app-icon.svg.

- [2026-12-09] **[Doc]**
  Updated CHANGELOG.md, docs/specs/visual-style-guide.md, and docs/devops.md with icon wiring and Auth logo URL.

- [2026-12-09] **[Verify]**
  Passed devops.py check and verified light and dark screenshots of both apps and wireframes.
  - All linters, 286 unit tests, 612 browser tests, and Gradle build passed.
  - Web app: [before light](T0034-use-the-support-webapp-hiscores-app-icons-favicons/webapp-before-light.png), [after light](T0034-use-the-support-webapp-hiscores-app-icons-favicons/webapp-after-light.png), [before dark](T0034-use-the-support-webapp-hiscores-app-icons-favicons/webapp-before-dark.png), [after dark](T0034-use-the-support-webapp-hiscores-app-icons-favicons/webapp-after-dark.png).
  - Admin: [before light](T0034-use-the-support-webapp-hiscores-app-icons-favicons/admin-before-light.png), [after light](T0034-use-the-support-webapp-hiscores-app-icons-favicons/admin-after-light.png), [before dark](T0034-use-the-support-webapp-hiscores-app-icons-favicons/admin-before-dark.png), [after dark](T0034-use-the-support-webapp-hiscores-app-icons-favicons/admin-after-dark.png).
  - Wireframes: [before light](T0034-use-the-support-webapp-hiscores-app-icons-favicons/wireframes-before-light.png), [after light](T0034-use-the-support-webapp-hiscores-app-icons-favicons/wireframes-after-light.png), [before dark](T0034-use-the-support-webapp-hiscores-app-icons-favicons/wireframes-before-dark.png), [after dark](T0034-use-the-support-webapp-hiscores-app-icons-favicons/wireframes-after-dark.png).

- [2026-12-09] **[Verify]**
  Recorded task outcomes.
  - Files touched: 16.
  - Lines touched: 229.
  - Reopenings: 0.

- [2026-12-09] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-09] **[Review]**
  Round 1 approved by @gemini: Approved.
  - Findings: [review-findings-1.md](T0034-use-the-support-webapp-hiscores-app-icons-favicons/review-findings-1.md).

- [2026-12-09] **[Complete]**
  Task completed successfully.

