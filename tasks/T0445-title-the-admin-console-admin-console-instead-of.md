---
id: T0445
owner: "@claude"
session: claude-20261213-2e9407
needs: []
branch: task/T0445-title-the-admin-console-admin-console-instead-of
worktree: .plan/work/T0445-title-the-admin-console-admin-console-instead-of
status: completed
started_at: "2026-12-13T08:51:38Z"
ended_at: "2026-12-13T08:57:01Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 2, duration_s: 234.0, input: 70, output: 10835, cache_read: 1905635, cache_write: 58718}
  review: {turns: 1, duration_s: 47.2, input: 16230, output: 1103, cache_read: 168192, cache_write: 0}
work_duration: 247.5
review_status: approved
review_round: 1
review_requested_at: "2026-12-13T08:56:07Z"
reviewed_by: "@codex"
review_session: codex-20261213-9d22e8
completion-commit: 41dba46fbe9b25fb4a866ac0aa4ff6a0dcb49925
---
# T0445: Title the Admin Console "Admin Console" instead of "Hiscores Admin"

## Goals
Show `Admin Console` as the brand and page title of the Admin Console, as Auth does.
See the technical spec for the places and tests.

## Task Execution Steps
- [x] **[Read]**      Read the technical spec and the Admin Console entry point.
- [x] **[Implement]** Change the e2e tests to expect the new title.
- [x] **[Verify]**    Run the changed tests and confirm they fail.
- [x] **[Implement]** Rename the title in the console and its page.
- [x] **[Verify]**    Run all Admin Console tests and take before and after screenshots.
- [x] **[Doc]**       Update the admin spec, the wireframes, and `CHANGELOG.md`.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-13] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-13] **[Verify]**
  Red: four console.spec.js runs failed on brand Hiscores Admin. Green: 64 Playwright, 38 Vitest, and lint passed. Before and after 1280 px screenshots and evidence are in validation-proof.md.

- [2026-12-13] **[Decide]**
  Kept the package.json description, outside the declared files, because it names the Hiscores console rather than its title.

- [2026-12-13] **[Verify]**
  Completion validation found 1 errors; pending fix turn 1 of 2.
  - TF020.

- [2026-12-13] **[Read]**
  Read the technical spec, admin/js/main.js, admin/index.html, and how the shared console frame renders the brand and document title.

- [2026-12-13] **[Implement]**
  Made both console.spec.js shell tests expect the brand Admin Console and the title Overview · Admin Console, signed in and signed out.

- [2026-12-13] **[Verify]**
  Red phase: console.spec.js failed 4 of 18 runs with Expected Admin Console, Received Hiscores Admin, as recorded in validation-proof.md.

- [2026-12-13] **[Implement]**
  Set TITLE in admin/js/main.js and the title and noscript text in admin/index.html to Admin Console.

- [2026-12-13] **[Doc]**
  Updated the brand in admin-spec.md and ui-wireframes.html, and added one FrontEnd entry to CHANGELOG.md.

- [2026-12-13] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-13] **[Review]**
  Round 1 approved by @codex: [Decided]** Approved.
  - Findings: [review-findings-1.md](T0445-title-the-admin-console-admin-console-instead-of/review-findings-1.md).

- [2026-12-13] **[Complete]**
  Task completed successfully.

