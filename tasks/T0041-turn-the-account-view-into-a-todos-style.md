---
id: T0041
owner: "@codex"
session: codex-20261211-c8b271
needs: []
branch: task/T0041-turn-the-account-view-into-a-todos-style
worktree: .plan/work/T0041-turn-the-account-view-into-a-todos-style
status: completed
started_at: "2026-12-11T17:03:53Z"
ended_at: "2026-12-11T17:30:33Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 2, duration_s: 1082.9, input: 133818, output: 17993, cache_read: 12870656, cache_write: 0}
  review: {turns: 2, duration_s: 473.5, input: 64910, output: 3678, cache_read: 1545600, cache_write: 0}
review_status: approved
review_round: 2
review_requested_at: "2026-12-11T17:26:21Z"
review_session: codex-20261211-a54901
work_duration: 1599.2
reviewed_by: "@codex"
completion-commit: 6bad489cad6b27a8d74508226096171f8e9c369b
---
# T0041: Turn the Account view into a Todos-style Settings view and align the Help view

## Goals
Rename Account to Settings at `#/settings`, keeping `#/account` as an alias, with the close button, Escape, and the account card last.
Visitors get Appearance and a sign-in card.
Keep Save profile disabled until changed, and fill Delete account.
Give Help the close button, shared release-notes rendering, and current help texts.
Follow the approved wireframes.
Completion check: `python scripts/devops.py check`
Size estimate: 9 files, 300 lines

### Declared Files
- webapp/src/js/views/account.js
- webapp/src/js/views/help.js
- webapp/src/js/main.js
- webapp/src/js/shell.js
- webapp/src/css/app.css
- webapp/src/service-worker.js
- webapp/tests/e2e/account.spec.js
- webapp/tests/e2e/help.spec.js
- CHANGELOG.md

## Task Execution Steps
- [x] **[Read]**      Read docs/design/ui-review-2026-12-09.md and the Todos sources named in the technical spec.
- [x] **[Implement]** Author failing tests for the new behavior.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Rework the two views.
- [x] **[Verify]**    Run `python scripts/devops.py check` and screenshot the screens at phone and desktop width, light and dark.
- [x] **[Doc]**       Update CHANGELOG.md and the affected documents.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-09] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-11] **[Read]**
  Reviewed the approved screen decisions and Todos Settings and Help sources.

- [2026-12-11] **[Verify]**
  Unit cases cover changed and unchanged time zones and visitor cards; browser scenarios cover visitor Settings and Help Escape navigation.

- [2026-12-11] **[Visual]**
  Captured visitor Settings and Help before and after at desktop and mobile in both themes; checked HTTP, console, requests, and overflow.
  - Captures: companion before-account and after-account PNGs.
  - Captures: companion before-help and after-help PNGs.

- [2026-12-11] **[Verify]**
  Project check passed; after the final Help text change, 214 web unit tests and 32 Help browser tests passed. Evidence is in validation-proof.md.

- [2026-12-11] **[Implement]**
  Reworked Settings cards, menu routing, and Help release rendering; preserved the account route alias.

- [2026-12-11] **[Doc]**
  Updated the changelog and current Help text to describe Settings.

- [2026-12-11] **[Visual]**
  Compared [before](T0041-turn-the-account-view-into-a-todos-style/before-account-mobile-dark.png) and [after](T0041-turn-the-account-view-into-a-todos-style/after-account-mobile-dark.png) Settings captures.

- [2026-12-11] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-11] **[Review]**
  Round 1 rejected by @codex: The project check passed, but signed-in Settings does not meet the approved card order.
  - Findings: [review-findings-1.md](T0041-turn-the-account-view-into-a-todos-style/review-findings-1.md).

- [2026-12-11] **[Implement]**
  Moved Danger zone before Account and aligned the Settings wireframe; added a browser regression assertion.

- [2026-12-11] **[Visual]**
  Compared signed-in [before](T0041-turn-the-account-view-into-a-todos-style/before-signed-in-mobile-dark.png) and [after](T0041-turn-the-account-view-into-a-todos-style/after-signed-in-mobile-dark.png) captures; desktop and mobile light and dark captures passed browser checks.

- [2026-12-11] **[Verify]**
  The order regression failed before the fix; all 40 affected browser tests and the full project check passed afterward.

- [2026-12-11] **[Review]**
  Round 2 requested (mode: agent).

- [2026-12-11] **[Review]**
  Round 2 approved by @codex: The Account card is last for signed-in users.
  - Findings: [review-findings-2.md](T0041-turn-the-account-view-into-a-todos-style/review-findings-2.md).

- [2026-12-11] **[Complete]**
  Task completed successfully.

