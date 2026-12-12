---
task: T0042
round: 1
verdict: rejected
blocking: 1
reviewer: "@gemini"
reviewed_at: 2026-12-12T12:20:02Z
reviewed_commit: "93c8528"
base_commit: "6bad489"
branch: task/T0042-rebuild-the-recycle-bin-and-inbox-views-on
session: antigravity-20261212-04b3b6
session_agent: antigravity
session_created_at: 2026-12-12T12:12:16Z
---
# Review Findings: Task T0042 (Round 1)

## Summary
Both views match the Todos patterns, wireframes, and batch API routes, and all relevant linters, unit tests, and 156 Playwright checks pass.
Rejected for one blocking mobile layout defect: opening single-row permanent deletion in the Recycle bin pushes `Keep` completely off-screen at phone width.

## Defects
1. **[Blocking] Single-row permanent deletion overflows the Recycle bin on phone screens (`webapp/src/js/views/recycle-bin.js`, `webapp/src/css/app.css`).**
   - In `row()`, `Restore` and `inlineConfirm(purgeButton, ...)` sit together inside `.bin-row__actions`, which sets `display: flex; flex: none` with no wrapping.
   - At 390 px viewport width, tapping `Delete permanently` widens `#main` from 390 px to 495 px (`scrollWidth: 495`, `clientWidth: 390`).
   - The `Delete` button clips past the right edge (`right: 396 px`), and `Keep` moves entirely off-screen (`left: 408 px`, `right: 482 px`).
   - The Todos baseline replaces `.bin-row__actions` with `.bin-row__confirm` while asking and sets `flex-basis: 100%` below `36rem` so the question fits cleanly inside the row.

## Process Gaps
- **[Non-blocking] Initial load failure in Inbox still starts auto-refresh (`webapp/src/js/views/inbox.js`).**
  - `load(true)` catches errors and detaches `element` to show the error banner, yet `load(true).then(...)` still attaches `attachAutoRefresh`.
  - A later background poll that succeeds updates `notes` and the top-bar unread badge while leaving the error banner on screen until the user clicks Retry.
- **[Non-blocking] Shared `inlineConfirm` cleanup entries accumulate across re-renders (`webapp/src/js/views/recycle-bin.js`).**
  - Calling the module-level `inlineConfirm` inside `row()` adds a cleanup entry on every `render()` without destroying prior row controllers.
  - Replacing the row's inline confirmation with Todos-style state rendering (or destroying prior row controllers on re-render) avoids retaining detached row nodes.

## Required Rework
1. Fix the Recycle bin's single-row permanent deletion confirmation on narrow viewports so `#main` does not overflow horizontally and both `Delete` and `Keep` remain fully inside the viewport at 390 px width (for example, hide or replace `.bin-row__actions` with a wrapping `.bin-row__confirm` block that takes `flex-basis: 100%` below `36rem`, matching Todos).
2. Add a browser regression check in `webapp/tests/e2e/recycle-bin.spec.js` that opens single-row `Delete permanently` and verifies `#main` does not overflow horizontally (`scrollWidth <= clientWidth`) and both confirmation buttons stay within `window.innerWidth`.
3. Re-run the webapp unit tests, `recycle-bin.spec.js`, and linters/design checks to verify the fix.
