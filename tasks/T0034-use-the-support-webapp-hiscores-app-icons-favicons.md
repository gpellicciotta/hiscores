---
id: T0034
owner: "@gemini"
needs: []
branch: task/T0034-use-the-support-webapp-hiscores-app-icons-favicons
worktree: .plan/work/T0034-use-the-support-webapp-hiscores-app-icons-favicons
status: active
started_at: "2026-12-08T23:32:42Z"
ended_at: —
review: agent
preview: none
protocol: standard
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
- [ ] **[Read]**      Read docs/specs/app-icons.md of support.webapp and how auth and todos.webapp wire their icons.
- [ ] **[Implement]** Author failing tests for the favicon, logo, manifest icons, and precache list.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Copy the icons, wire up both apps and the wireframes, and remove app-icon.svg.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and screenshot both apps and the wireframes in light and dark themes.
- [ ] **[Doc]**       Update CHANGELOG.md, the visual style guide, and docs/devops.md.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.
