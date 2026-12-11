---
id: T0038
owner: "@codex"
session: codex-20261211-de15a5
needs: []
branch: task/T0038-replace-the-search-field-and-new-game-buttons
worktree: .plan/work/T0038-replace-the-search-field-and-new-game-buttons
status: completed
started_at: "2026-12-11T15:35:32Z"
ended_at: "2026-12-11T16:29:38Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 4, duration_s: 2170.2, input: 248421, output: 59046, cache_read: 47649280, cache_write: 0}
  review: {turns: 2, duration_s: 279.1, input: 66798, output: 3749, cache_read: 963712, cache_write: 0}
work_duration: 3245.3
review_status: approved
review_round: 2
review_requested_at: "2026-12-11T16:28:40Z"
review_session: codex-20261211-3ebf6f
reviewed_by: "@codex"
completion-commit: d232bbccf6c2bc398411f972d7ec9c3987f1e805
---
# T0038: Replace the search field and New game buttons with a Todos-style bottom search-and-add bar

## Goals
On Games and My games, pin one "Search or add a game" bar at the bottom, as the Todos lists bar does.
Typing filters; Add creates the game and opens its editor; visitors only search.
Add is disabled while the name is blank or taken, and the bar says why.
Remove the top search field, the New game button, and the floating button.
Follow the approved wireframes.
Completion check: `python scripts/devops.py check`
Size estimate: 8 files, 300 lines

### Declared Files
- webapp/src/js/views/dashboard.js
- webapp/src/js/views/my-games.js
- webapp/src/js/views/add-bar.js
- webapp/src/css/app.css
- webapp/src/service-worker.js
- webapp/tests/unit/add-bar.test.js
- webapp/tests/e2e/views.spec.js
- CHANGELOG.md

## Task Execution Steps
- [x] **[Read]**      Read docs/design/ui-review-2026-12-09.md and the Todos sources named in the technical spec.
- [x] **[Implement]** Author failing tests for the new behavior.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Build the bar and use it in both views.
- [x] **[Verify]**    Run `python scripts/devops.py check` and screenshot the screens at phone and desktop width, light and dark.
- [x] **[Doc]**       Update CHANGELOG.md and the affected documents.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-09] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-11] **[Verify]**
  Unit cases: blank and duplicate names, filtering, Enter and Escape. End-to-end: search, create, open editor, and visitor search-only.

- [2026-12-11] **[Verify]**
  Baseline browser test passed in four viewports; red unit suite fails because add-bar.js is not implemented. Work remains incomplete.

- [2026-12-11] **[Visual]**
  Inspected before and after screens and gallery at phone and desktop widths in light and dark themes; browser checks passed.
  - [Screenshots and validation proof](T0038-replace-the-search-field-and-new-game-buttons/validation-proof.md).

- [2026-12-11] **[Visual]**
  Representative captures: [before phone](T0038-replace-the-search-field-and-new-game-buttons/before-my-games-mobile-dark.png), [after phone](T0038-replace-the-search-field-and-new-game-buttons/after-games-mobile-light.png), and [after desktop](T0038-replace-the-search-field-and-new-game-buttons/after-my-games-desktop-dark.png).

- [2026-12-11] **[Verify]**
  Ran python scripts/devops.py check; Playwright PID 5416 and web server PID 36240. Full output is retained with validation evidence.

- [2026-12-11] **[Decided]**
  Added registered-user name availability lookup because deleted games reserve names but do not appear in public listings; creation still handles conflicts.

- [2026-12-11] **[Size]**
  Additional files support availability, design documentation, and obsolete test updates.
  - server/src/main/java/com/pellicciotta/hiscores/server/GameRepository.java.
  - server/src/main/java/com/pellicciotta/hiscores/server/GameRoutes.java.
  - server/src/test/java/com/pellicciotta/hiscores/server/GameRoutesTest.java.
  - server/src/test/java/com/pellicciotta/hiscores/server/GameRepositoryIntegrationTest.java.
  - server/src/test/java/com/pellicciotta/hiscores/server/ServerEndToEndTest.java.

- [2026-12-11] **[Size]**
  Additional files connect and document the bar and keep existing tests current.
  - webapp/src/js/api.js.
  - webapp/tests/unit/api.test.js.
  - webapp/tests/e2e/game-editor.spec.js.
  - webapp/src/demo/visual-style-gallery.html.
  - docs/design/ui-wireframes.html.
  - docs/specs/visual-style-guide.md.
  - docs/specs/rest-api-spec.md.

- [2026-12-11] **[Size]**
  Size note: The availability route and bar must ship together; deleted names cannot be checked through existing public listings.

- [2026-12-11] **[Verify]**
  Project check passed: 600 web-app and 64 admin browser tests; MariaDB integration tests skipped because no test database was configured.

- [2026-12-11] **[Verify]**
  Recorded task outcomes and verification evidence.
  - Files touched: 20.
  - Lines touched: 406 counted.
  - Reopenings: 0.

- [2026-12-11] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-11] **[Review]**
  Round 1 rejected by @codex: [Decided]** Rejected: a transient request failure leaves the visible Add action disabled without an accessible retry control.
  - Findings: [review-findings-1.md](T0038-replace-the-search-field-and-new-game-buttons/review-findings-1.md).

- [2026-12-11] **[Verify]**
  Rework tests cover visible retries after failed availability checks and failed creation, preserving the name and opening the editor.

- [2026-12-11] **[Visual]**
  Inspected the retry error state and gallery in light and dark themes at phone and desktop widths.
  - [Before](T0038-replace-the-search-field-and-new-game-buttons/before-retry-games-mobile-light.png) and [after](T0038-replace-the-search-field-and-new-game-buttons/after-retry-games-mobile-light.png).
  - [Desktop](T0038-replace-the-search-field-and-new-game-buttons/after-retry-my-games-desktop-dark.png) and [gallery](T0038-replace-the-search-field-and-new-game-buttons/after-retry-gallery-mobile-dark.png).

- [2026-12-11] **[Verify]**
  Ran python scripts/devops.py check; web-app Playwright PID 35644 and server PID 32352. Output is retained with the proof.

- [2026-12-11] **[Verify]**
  Restarted interrupted project check; web-app Playwright PID 24288 and server PID 16336.

- [2026-12-11] **[Implement]**
  Added a visible Retry action for failed name checks and creation; preserved input and prevented Reset during submission.

- [2026-12-11] **[Verify]**
  Review rework passed the project check: 608 web-app and 64 admin browser tests; database integration remains skipped without configuration.
  - Files touched: 20.
  - Lines touched: 451 counted.
  - Reopenings: 1.

- [2026-12-11] **[Review]**
  Round 2 requested (mode: agent).

- [2026-12-11] **[Review]**
  Round 2 approved by @codex: [Decided]** Approved.
  - Findings: [review-findings-2.md](T0038-replace-the-search-field-and-new-game-buttons/review-findings-2.md).

- [2026-12-11] **[Complete]**
  Task completed successfully.

