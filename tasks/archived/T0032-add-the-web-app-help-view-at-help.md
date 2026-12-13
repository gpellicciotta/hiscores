---
id: T0032
owner: "@gemini"
session: antigravity-20261208-440594
needs: []
branch: task/T0032-add-the-web-app-help-view-at-help
worktree: .plan/work/T0032-add-the-web-app-help-view-at-help
status: completed
started_at: "2026-12-08T22:51:32Z"
ended_at: "2026-12-08T23:09:17Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 2, duration_s: 813.2, input: 308186, output: 53857, cache_read: 11913106, cache_write: 0}
  review: {turns: 1, duration_s: 222.6, input: 154952, output: 15770, cache_read: 2623815}
work_duration: 1063.8
contributors: "@claude"
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T23:05:28Z"
reviewed_by: "@gemini"
review_session: antigravity-20261209-b6c3c1
completion-commit: 30c9db73540fd4dbd1ebd16907087246e7d69575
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
- [x] **[Read]**      Read the help screen of the wireframes and the Get the Changelog and Get the Status entries of docs/specs/rest-api-spec.md.
- [x] **[Implement]** Author failing unit and Playwright tests for the behavior in the technical specification.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Implement the view and its routes until the new tests pass.
- [x] **[Verify]**    Run `python scripts/devops.py check` and compare the screen with its wireframe at phone and desktop width.
- [x] **[Doc]**       Update CHANGELOG.md and bump the VERSION of service-worker.js with the new precached files.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-08] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-09] **[Read]**
  Read the help wireframe, Get the Status and Get the Changelog specs, and the auth and todos.webapp help views.

- [2026-12-09] **[Decided]**
  Built the view on vendored createHelpPage with separate usage cards, FAQ collapsibles, and per-release changelog cards.

- [2026-12-09] **[Implement]**
  Authored 12 unit tests and 7 Playwright specs; confirmed both suites failed before implementing help.js.

- [2026-12-09] **[Implement]**
  Added views/help.js, wired /help in main.js, and bumped service-worker.js to VERSION 10 with help.js precached.

- [2026-12-09] **[Verify]**
  Ran devops.py check (exit 0) and visually compared desktop and mobile light/dark screenshots against the #help wireframe.

- [2026-12-09] **[Doc]**
  Updated CHANGELOG.md, bumped service-worker VERSION to 10, and recorded proof and screenshots in validation-proof.md.

- [2026-12-09] **[Verify]**
  Recorded task outcomes.
  - Files touched: 2.
  - Lines touched: 5.
  - Reopenings: 0.

- [2026-12-09] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-09] **[Review]**
  Round 1 approved by @gemini: Approved.
  - Findings: [review-findings-1.md](T0032-add-the-web-app-help-view-at-help/review-findings-1.md).

- [2026-12-09] **[Complete]**
  Task completed successfully.

