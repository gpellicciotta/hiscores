---
id: T0445
owner: "@claude"
session: claude-20261213-2e9407
needs: []
branch: task/T0445-title-the-admin-console-admin-console-instead-of
worktree: .plan/work/T0445-title-the-admin-console-admin-console-instead-of
status: active
started_at: "2026-12-13T08:51:38Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0445: Title the Admin Console "Admin Console" instead of "Hiscores Admin"

## Goals
Show `Admin Console` as the brand and page title of the Admin Console, as Auth does.
See the technical spec for the places and tests.

## Task Execution Steps
- [ ] **[Read]**      Read the technical spec and the Admin Console entry point.
- [ ] **[Implement]** Change the e2e tests to expect the new title.
- [ ] **[Verify]**    Run the changed tests and confirm they fail.
- [ ] **[Implement]** Rename the title in the console and its page.
- [ ] **[Verify]**    Run all Admin Console tests and take before and after screenshots.
- [ ] **[Doc]**       Update the admin spec, the wireframes, and `CHANGELOG.md`.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-13] **[Doc]**
  Companion task file scaffolded at task creation.
