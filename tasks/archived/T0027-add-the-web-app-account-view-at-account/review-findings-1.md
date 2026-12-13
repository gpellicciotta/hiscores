---
task: T0027
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T20:58:34Z
reviewed_commit: "732597e"
base_commit: "ef4d74a"
branch: task/T0027-add-the-web-app-account-view-at-account
session: claude-20261208-b5eb90
session_agent: claude-code
session_created_at: 2026-12-08T20:53:29Z
---
# Review Findings: Task T0027 (Round 1)

## Summary
The work meets every goal. `#/account` replaces `#/settings` with separate, gapped Profile, Appearance, Session, and Danger zone cards.
- Profile saves the time zone with `PUT /api/users/me`.
- Sign out lives only in the Session card; the account menu now links to Account.
- The Danger zone sends `delete` after an inline confirmation, then shows the 30-day notice with Undo (`undo-delete`), as the REST spec defines. It also handles `own-admin-account`.
- Style guide deviations and the gallery specimen are recorded.

Verification I ran:
- `python scripts/devops.py check` exited 0 (vitest 100 and 38 passed, pytest 63 passed, lint clean).
- `npx playwright test tests/e2e/account.spec.js` passed 40 of 40 across the four projects.
- The desktop screenshot matches the intent of the wireframe.

## Defects
None.

## Process Gaps
- Non-blocking: the diff touches files beyond the Declared Files (`shell.js`, `app.css`, the style guide, the gallery, `auth.spec.js`, `smoke.spec.js`). The Execution Log notes this, and each change follows from the goals.
- Non-blocking: the Danger zone heading uses `card__title` on an `h2` inside a `danger-zone` element that has its own padding. That is a minor styling inconsistency; the gallery specimen uses a plain `h3`.

## Required Rework
None.
