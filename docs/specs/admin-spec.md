# Admin Console Specification

Desktop web administration interface served at `/admin` (`R9`, `R14`).
The wireframes of every screen are in [ui-wireframes.html](../design/ui-wireframes.html); the routes it calls are in [rest-api-spec.md](rest-api-spec.md).
The layout, controls, and wording follow the Admin Consoles of [Auth](https://auth.pellicciotta.com) and the ToDo's server, and deviate only where Hiscores differs.

---

## Scope and Layout
- Served from `admin/` at `/admin` on the same origin as the REST API, requiring no CORS.
- Built with vanilla ES modules using the vendored [support.webapp](https://github.com/gpellicciotta/support.webapp) design system at `/admin/vendor/design/` and the `neutral` look.
- Uses the wide shell layout: sidebar, top bar with a round account button, main content area, and optional detail side panel.
- The account button is a round avatar with the user's initials; its menu shows the user name, a link back to Hiscores, and Sign out.
- Restricted to authenticated users holding the `admin` realm; non-admins see an access-denied notice with a link back to `/`
  ([wireframe](../design/ui-wireframes.html#admin-access-denied)).
- Uses hash routes `#/overview`, `#/users`, `#/users/{{user-id}}`, `#/games`, `#/tokens`, `#/logs`, and `#/changelog`, defaulting to `#/overview`.
- Sends `Client-Version: hiscores.admin/{{version}}` and signs in through the same Auth flow as the SPA, sharing its session.
- Shows the brand `Hiscores Admin` in the top bar and keeps the sidebar to the six screens below, with `Back to Hiscores` at its end.
- Never lets two bordered elements touch: buttons, chips, inputs, and cards keep at least one spacing step between them.
- Puts every destructive action of a card or panel in a `Danger zone` at its end, with a sentence that says what happens and a right-aligned button.

---

## Screens

### Overview (`#/overview`)
[Wireframe](../design/ui-wireframes.html#admin-overview).
- Calls `GET /api/status` and polls every 30 seconds while visible; an admin caller receives `logged-in-session-count` too.
- Displays server status, uptime, version, environment, database status and version, and active session count.
- Shows the version as a link to `#/changelog`.

### Users (`#/users`, `#/users/{{user-id}}`)
[Wireframe](../design/ui-wireframes.html#admin-users).
- Calls `GET /api/users` with paging and renders a table of ID, name, email, roles, last active time, and account state.
  Accounts marked for deletion are always listed with the state `Marked for deletion`.
- The filter box and the state selector filter the loaded rows in the browser.
- Selecting a row opens the side detail panel with profile edit (`PUT /api/users/{{user-id}}`).
  Its Danger zone holds mark for deletion and undo (`PUT` with `delete` or `undo-delete`) and permanent delete (`DELETE /api/users/{{user-id}}`, behind a confirmation).
- Prevents admins from deleting or marking their own account.

### Games and Tokens (`#/games`, `#/tokens`)
[Games wireframe](../design/ui-wireframes.html#admin-games) and [tokens wireframe](../design/ui-wireframes.html#admin-tokens).
- `#/games` lists all games across owners (`GET /api/games` with paging) with owner name, `score-count`, and a Details button per row.
  The filter box filters the loaded rows in the browser.
  Details opens the side panel with the game's facts and its `add-score` tokens (`GET /api/games/{{game-id}}/add-score-tokens`).
  The panel's Danger zone deletes the game for good (`DELETE /api/games/{{game-id}}`) behind a confirmation, since an administrator cannot restore other owners' games.
- `#/tokens` calls `GET /api/tokens` with paging to show active and expired session and `add-score` tokens, with in-place revocation (`DELETE /api/tokens/{{token-id}}`).
- Marks the caller's own active session token (`current` is `true`) as `Your session` and disables its Revoke button.

### Logs (`#/logs`)
[Wireframe](../design/ui-wireframes.html#admin-logs).
- Calls `GET /api/logs` once, without paging, and displays recent in-memory server log entries (time, severity chip, logger name, message).
- The level selector and the text box filter the loaded entries in the browser, which hold the whole buffer of at most 1000 entries.
  The level keeps entries of exactly that severity; the route's `level` and `q` parameters stay available to other clients.

### Changelog (`#/changelog`)
[Wireframe](../design/ui-wireframes.html#admin-changelog).
- Calls `GET /api/changelog` and shows each release as a card: version, status chip, date, and its entries grouped by category.
- Marks the version in development; shows "This server has no CHANGELOG.md" when the route answers `404`.
