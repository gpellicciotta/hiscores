---
id: T0447
owner: ~
needs: []
branch: —
worktree: —
status: suspended
started_at: —
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0447: Show the app icon in the top bar of the Admin Console

## Goals
Show the Hiscores icon before the title in the top bar of the Admin Console.
It needs a support.webapp release that holds its task T0318.
See the technical spec for the details and tests.

## Task Execution Steps
- [ ] **[Read]**      Read the technical spec and the upgrade notes of the new support.webapp release.
- [ ] **[Implement]** Add the failing e2e test of the technical spec.
- [ ] **[Verify]**    Run the new test and confirm it fails.
- [ ] **[Implement]** Upgrade the vendored design system of the Admin Console and pass the icon.
- [ ] **[Verify]**    Run all Admin Console tests and the design check, and take before and after screenshots.
- [ ] **[Doc]**       Update the admin spec, the wireframes, the devops guide, and `CHANGELOG.md`.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-13] **[Doc]**
  Companion task file scaffolded at task creation.
