---
task: T0028
round: 1
verdict: rejected
blocking: 3
reviewer: "@gemini"
reviewed_at: 2026-12-08T21:25:11Z
reviewed_commit: "6c76c28"
base_commit: "020d280"
branch: task/T0028-add-the-web-app-game-editor-at-games
session: antigravity-20261208-658111
session_agent: antigravity
session_created_at: 2026-12-08T21:18:39Z
---
# Review Findings: Task T0028 (Round 1)

## Summary
Rejected for 3 blocking defects found during code inspection and test execution. The core game editor (`#/games/new` and `#/games/{{game-id}}/edit`), API calls (`POST /api/games`, `PUT /api/games/{{game-id}}` with `If-Match`, `409 duplicate-game-name`, `412 stale-revision`, prune confirmation, Danger zone soft delete with Undo), My games `New game` button/FAB and `Edit` links, and service worker precache updates match the goals and wireframes well. However, a new Playwright test failed during verification due to an unscoped toast locator racing the live region, the `Score count` field drops its custom `badInput`/`stepMismatch` validation messages, and leaving the editor leaks `attachForm` listeners and leaves any open confirmation modal stuck over the next route.

## Defects
1. **[Blocking] Flaky/failing Playwright toast assertions (`webapp/tests/e2e/game-editor.spec.js`, lines 90, 150, 227).**
   - Running `npx playwright test tests/e2e/game-editor.spec.js --reporter=line --workers=4` failed on `[desktop-light] › new game › creates the game with POST /api/games and opens its leaderboard` with a strict mode violation: `getByText('Pong was created.')` matched both `<p class="toast__text">Pong was created.</p>` and `<div role="status" aria-live="polite" class="visually-hidden" data-live-region="polite">Pong was created.</div>`.
   - `live-region.js` populates the visually hidden polite region 100 ms after `createToast` shows the toast, and Playwright treats `.visually-hidden` as visible. Whenever `expect(page).toHaveURL(...)` takes at least 100 ms, lines 90, 150, and 227 fail strict mode.
2. **[Blocking] Custom `badInput` and `stepMismatch` messages on `Score count` are discarded (`webapp/src/js/views/game-editor.js`, lines 193–197 and 322–330).**
   - `messages: { badInput: SCORE_COUNT_ERROR, stepMismatch: SCORE_COUNT_ERROR }` is passed to `fieldMarkup(...)`, which calls `createField(...)` and immediately calls `field.destroy()`, discarding all JS-only `attachField` options.
   - `attachForm(...)` on lines 322–330 only passes `validate` for `'score-count'` without `messages`. Because `<input type="number">` checks native validity before `validate`, entering a decimal like `12.5` (`stepMismatch`) or malformed numeric input like `1e` (`badInput`) shows the raw browser `validationMessage` instead of `SCORE_COUNT_ERROR`.
3. **[Blocking] Confirmation `<dialog>` and `attachForm` listeners are not cleaned up on view leave or reload (`webapp/src/js/views/game-editor.js`, lines 129–144, 286–290, 322–337).**
   - `ask()` appends `<dialog>` to `doc.body`, and `showEditor`'s cleanup only sets `live = false`. Navigating away (for example via browser Back) while a prune or delete confirmation modal is open leaves the modal open in the top layer blocking the next route (unlike `todos.webapp/src/js/views/list-editor.js`, which closes open dialogs on destroy).
   - `attachForm(form, ...)` registers document-level pointer capture listeners via `attachField` (`acquirePointerState`), but its returned controller's `destroy()` is never called on leave or before `Load latest` re-renders the form.
   - In `remove()` (lines 287–289), `if (!live)` is not checked after `await api.updateGame(...)` before setting `win.location.hash = '#/my-games'`.

## Process Gaps
- **[Non-blocking] Extra vertical gap above the game list on phones (`webapp/src/js/views/my-games.js`, lines 26–29, 53).** `placeNewGame` hides `create` (`<a>`) instead of its `<div class="form__actions">` wrapper, leaving an empty grid item in `.app__main` on narrow viewports (visible between `before-my-games-phone.png` and `after-my-games-phone.png`). Hiding the wrapper removes the double gap.
- **[Non-blocking] Prune warning flashes for invalid counts below 3 (`webapp/src/js/views/game-editor.js`, line 50).** `isShrinking(25, '1')` returns `true`, so typing `1` or `2` transiently shows `"Saving keeps only the top 1 scores..."` even though values below `SCORE_COUNT_MIN` (3) cannot be saved.
- **[Non-blocking] Placeholder syntax in `CHANGELOG.md` (line 12).** Uses `#/games/{game-id}/edit` instead of the project's double-brace mustache syntax `#/games/{{game-id}}/edit` used elsewhere in `CHANGELOG.md`.

## Required Rework
1. Scope all toast text assertions in `webapp/tests/e2e/game-editor.spec.js` (lines 90, 150, 227) to the toast or notifications region (e.g., `page.getByRole('region', { name: 'Notifications' }).getByText(...)` or `page.locator('.toast').getByText(...)`) so they never collide with the polite live region.
2. Move `messages: { badInput: SCORE_COUNT_ERROR, stepMismatch: SCORE_COUNT_ERROR }` from `fieldMarkup(...)` into `attachForm`'s `fields['score-count']` options in `webapp/src/js/views/game-editor.js`, and add an automated test covering decimal or malformed numeric input (such as `12.5`) showing `Score count must be a whole number from 3 to 1000.`.
3. Clean up `game-editor.js` on leave and before re-render: destroy the active `attachForm` controller, close any open confirmation `<dialog>` created by `ask()`, and guard navigation in `remove()` with `if (!live)` after `await api.updateGame(...)`.
4. Re-run the unit tests, Playwright suite (`game-editor.spec.js` and full `webapp` suite), and `python scripts/devops.py check`.
