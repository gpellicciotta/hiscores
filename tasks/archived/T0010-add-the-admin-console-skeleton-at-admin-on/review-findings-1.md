---
task: T0010
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T11:47:00Z
reviewed_commit: "cc70895"
base_commit: "05270d5"
branch: task/T0010-add-the-admin-console-skeleton-at-admin-on
session: claude-20261208-bc2eff
session_agent: claude-code
session_created_at: 2026-12-08T11:45:39Z
---
# Review Findings: Task T0010 (Round 1)

## Summary
The work meets the goal: `admin/` is a working Admin Console skeleton on the vendored support.webapp v0.6.0 `neutral` look.
It has the six routes, Auth sign-in with a `state` check, sign-out, a 401 handler, and an access-denied notice for users without the `admin` realm.
It sends `Client-Version: hiscores.admin/0.1.0`; the web app service worker now leaves `/admin` to the network.
I ran `python scripts/devops.py check` in the worktree and it exited 0:
- Markdown, Ruff, ESLint, and design conformance lint passed.
- Web app: 69 unit tests passed. Admin: 14 unit tests passed.
- Scripts: 27 tests passed.
- Playwright: 44 web app and 18 Admin Console browser tests passed.
- Gradle build succeeded, including `AdminAppServingTest`.

The working tree stayed clean after the run.
The spec, devops guide, style guide, wireframes, and CHANGELOG are updated and consistent with the code.
The execution log and `validation-proof.md` match what I reproduced.

## Defects
None.

## Process Gaps
- Non-blocking: the proof says `api.js` `clientName` was implemented before its unit test, so it was not test-first.
  The test exists and passes, so no deliverable is affected.
- Non-blocking: the Auth relying-party registration `hiscore` must accept the `/admin/` return URL.
  No automated test can check this, because the Playwright tests mock Auth.
  `docs/devops.md` and the execution log already flag it.
  A human must confirm the registration before the first real sign-in at `/admin/`.
- Non-blocking: about 26k of the 26.7k added lines are vendored design files, so the diff is hard to review.
  The technical spec explains this, and the vendoring is reproducible through `design.json`.

## Required Rework
None.
