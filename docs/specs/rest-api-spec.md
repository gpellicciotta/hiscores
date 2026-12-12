# REST API Specification

HTTP JSON REST API contract between the Hiscores server, the SPA, and the Admin Console.
The data model lives in [data-model-spec.md](data-model-spec.md); the screens that call these routes are in [ui-wireframes.html](../design/ui-wireframes.html).

---

## Summary
- Authentication and sessions (`R1`, `R12`):

  | Method   | Path                       | State   | Does                                                                |
  | :------- | :------------------------- | :------ | :------------------------------------------------------------------ |
  | `GET`    | `/api/auth-token/callback` | served  | Validate an Auth authorization code and return a one-time passcode. |
  | `POST`   | `/api/auth-token`          | served  | Exchange the one-time passcode for a 30-day session token.          |
  | `DELETE` | `/api/auth-token`          | served  | Revoke the current session token, which signs the user out.         |

- Users (`R1`, `R9`):

  | Method   | Path                     | State   | Does                                                   |
  | :------- | :----------------------- | :------ | :----------------------------------------------------- |
  | `GET`    | `/api/users`             | served  | List user accounts.                                    |
  | `GET`    | `/api/users/{{user-id}}` | served  | Get one user account.                                  |
  | `PUT`    | `/api/users/{{user-id}}` | served  | Update an account, mark it for deletion, or undo that. |
  | `DELETE` | `/api/users/{{user-id}}` | served  | Delete an account permanently.                         |

- Games (`R2`, `R3`):

  | Method   | Path                           | State   | Does                                                      |
  | :------- | :----------------------------- | :------ | :-------------------------------------------------------- |
  | `GET`    | `/api/games`                   | planned | List games.                                               |
  | `POST`   | `/api/games`                   | planned | Create a game.                                            |
  | `GET`    | `/api/games/name-availability` | served  | Check whether a game name is available.                   |
  | `GET`    | `/api/games/{{game-id}}`       | planned | Get one game.                                             |
  | `PUT`    | `/api/games/{{game-id}}`       | planned | Update a game, move it to the recycle bin, or restore it. |
  | `DELETE` | `/api/games/{{game-id}}`       | planned | Delete a game permanently.                                |

- Add-score tokens (`R4`):

  | Method   | Path                                                   | State   | Does                                    |
  | :------- | :----------------------------------------------------- | :------ | :-------------------------------------- |
  | `GET`    | `/api/games/{{game-id}}/add-score-tokens`              | served  | List the add-score tokens of a game.    |
  | `POST`   | `/api/games/{{game-id}}/add-score-tokens`              | served  | Create an add-score token.              |
  | `GET`    | `/api/games/{{game-id}}/add-score-tokens/{{token-id}}` | served  | Get one add-score token.                |
  | `DELETE` | `/api/games/{{game-id}}/add-score-tokens/{{token-id}}` | served  | Revoke one add-score token.             |
  | `DELETE` | `/api/games/{{game-id}}/add-score-tokens`              | served  | Revoke every add-score token of a game. |

- Scores (`R3`, `R5`, `R6`, `R7`):

  | Method   | Path                                                 | State   | Does                                      |
  | :------- | :--------------------------------------------------- | :------ | :---------------------------------------- |
  | `GET`    | `/api/games/{{game-id}}/scores`                      | served  | List the ranked top scores of a game.     |
  | `POST`   | `/api/games/{{game-id}}/scores`                      | served  | Submit a score to a game.                 |
  | `GET`    | `/api/games/{{game-id}}/scores/{{score-id}}`         | served  | Get one score.                            |
  | `DELETE` | `/api/games/{{game-id}}/scores/{{score-id}}`         | served  | Move a score to the recycle bin.          |
  | `POST`   | `/api/games/{{game-id}}/scores/{{score-id}}/restore` | served  | Restore a score from the recycle bin.     |
  | `GET`    | `/api/users/{{user-id}}/scores`                      | served  | List the scores of one user across games. |

- Recycle bin (`R18`):

  | Method   | Path                                   | State  | Does                                                                |
  | :------- | :------------------------------------- | :----- | :------------------------------------------------------------------ |
  | `GET`    | `/api/recycle-bin`                     | served | List the deleted games and scores the caller may restore.           |
  | `POST`   | `/api/recycle-bin/restore`             | served | Restore several recycle bin entries.                                |
  | `POST`   | `/api/recycle-bin/purge`               | served | Delete several recycle bin entries for good.                        |
  | `DELETE` | `/api/recycle-bin/games/{{game-id}}`   | served | Delete a game from the recycle bin for good.                        |
  | `DELETE` | `/api/recycle-bin/scores/{{score-id}}` | served | Delete a score from the recycle bin for good.                       |
  | `DELETE` | `/api/recycle-bin`                     | served | Empty the recycle bin.                                              |

- Notifications (`R17`):

  | Method   | Path                                          | State  | Does                                      |
  | :------- | :-------------------------------------------- | :----- | :---------------------------------------- |
  | `GET`    | `/api/notifications`                          | served | List the notifications of the caller.     |
  | `POST`   | `/api/notifications/read`                     | served | Mark several notifications as read.       |
  | `POST`   | `/api/notifications/discard`                  | served | Discard several notifications.            |
  | `POST`   | `/api/notifications/{{notification-id}}/read` | served | Mark one notification as read.            |
  | `DELETE` | `/api/notifications/{{notification-id}}`      | served | Discard one notification.                 |
  | `POST`   | `/api/notifications/clear-all`                | served | Discard every notification of the caller. |

- Operations and diagnostics (`R9`):

  | Method   | Path                       | State   | Does                                        |
  | :------- | :------------------------- | :------ | :------------------------------------------ |
  | `GET`    | `/api`                     | served  | List every route with its realms.           |
  | `GET`    | `/api/version`             | served  | Return the server version.                  |
  | `GET`    | `/api/status`              | served  | Return health, uptime, and database status. |
  | `GET`    | `/api/changelog`           | served  | Return the release notes of the server.     |
  | `DELETE` | `/api/server`              | served  | Shut the server down gracefully.            |
  | `GET`    | `/api/logs`                | served  | List recent in-memory log entries.          |
  | `GET`    | `/api/tokens`              | served  | List every session and add-score token.     |
  | `DELETE` | `/api/tokens/{{token-id}}` | served  | Revoke any token by identifier.             |

- Local review instance, outside `/api` and absent in production:

  | Method | Path                | State  | Does                                                      |
  | :----- | :------------------ | :----- | :-------------------------------------------------------- |
  | `GET`  | `/__review/session` | served | Return the review server start identifier.                |
  | `POST` | `/__review/session` | served | Open a separate review session.                           |

---

## Conventions
- **Base path:** every route lives under `/api` on the origin that serves the SPA and the Admin Console.
- **Content type:** `application/json; charset=utf-8` for every request and response body.
- **Shared contract:** the routes under `/api/auth-token`, `/api/users`, and `/api/tokens` use the request and response shapes of the ToDo's server.
  Clients written for one server sign in to and administer the other without changes.
  Hiscores adds only optional fields (`timezone`, `game-id`, `game-name`, `last-activity-time`).
- **JSON keys and enum values:** lowercase `kebab-case`.
  An optional field without a value is sent as `null`, never omitted; a request may omit an optional field.
- **Timestamps:** UTC ISO-8601 with a `Z` suffix and second precision, such as `2026-11-24T10:15:01Z`.
  `achievement-time` and `creation-time` of a score keep milliseconds (`.SSS`), because they order the leaderboard.
  Requests accept any UTC offset; a time later than the server receive time is clamped to it.
- **Identifiers:** positive integers, as in the database.
  **[Decided]** Keep integer identifiers.
  Rejected: client-generated UUIDv7, which suits offline creation, but Hiscores has no offline use and the schema already uses `BIGINT`.
  A malformed identifier returns `400 invalid-identifier`.
- **Placeholders:** `{{user-id}}` accepts `me` for the authenticated user wherever it appears; `me` without a session returns `401 unauthorized`.
  `{{game-id}}`, `{{score-id}}`, `{{token-id}}`, and `{{notification-id}}` are integers; `{{token}}` is a secret string.
- **Roles:** each entry names the role it needs.
  - Public: no credentials.
  - Registered: a user session token.
  - Owner: the registered user who owns the game.
  - Self: the user the route addresses.
  - Admin: a registered user whose `realms` contain `admin`.
  - Token: an `add-score` token of the game.
- **Realms:** `realms` of an account holds `owner` for every account and `admin` for administrators.
  The realm `owner` is the ToDo's server name for a registered user; it does not mean the owner of a game.
- **Authentication:** `Authorization: Bearer {{token}}`, with a session token or an `add-score` token.
  A signed-in user who submits a score through a sharing link sends the session token in `Authorization` and the game's token in `X-Add-Score-Token`.
  A request without credentials is public; credentials that are unknown, expired, or of the wrong type return `401 unauthorized`, even on a public route.
  An expired token counts as missing.
  A route that needs a role returns `401 unauthorized` without the needed credentials and `403 forbidden` with them but without the role.
- **Errors:** every error has a body `{"status": "error", "code": "{{error-code}}", "message": "...", "details": "..."}`.
  `details` is optional; `message` names the failing field or resource and never holds a stack trace.
  **[Decided]** Add a stable `code` next to `message`.
  Rejected: message only, which makes clients match English text.
- **Visibility:** a resource the caller cannot see returns `404`; a visible one without the needed role returns `403`.
- **Errors every route can give:**
  - `400 invalid-identifier`, `400 invalid-parameter`, or `400 invalid-body` (malformed syntax or fields).
  - `401 unauthorized` (missing or invalid credentials).
  - `403 forbidden` (the caller lacks the role).
  - `426 upgrade-required` (the `Client-Version` is below the configured minimum; see below).
  - `429 too-many-requests` (the per-IP throttle is exceeded; see below).
  - `503 unavailable` (the server is starting or stopping).
  - `404 not-found` for a path without a route, and `405 method-not-allowed` with an `Allow` header for a known path called with another method.
  - `500 internal-error` for an unexpected failure; the message never names the cause.
- **Paging:** collections that can grow without bound accept `page`, `page-bookmark`, and `page-size`.
  - Without `page`, the response is a JSON array of every matching element.
  - With `page` (`first`, `next`, `prev`, `last`), the response is a [`Page`](#page) envelope.
  - `page-size` defaults to 50 and has a maximum of 200; a larger value returns `400 invalid-parameter`.
  - Bookmarks are opaque: clients pass them back unchanged.
  - `next` and `prev` need `page-bookmark`; a missing or foreign bookmark returns `400 invalid-parameter`.
  - Paged routes: users, games, add-score tokens, tokens, logs, and personal scores.
  - The scores of one game are not paged: a game keeps at most 1000 scores and rank is positional, so `limit` selects the top part.
  - Notifications and the recycle bin are not paged: the server keeps at most 100 notifications per user, and deleted items leave after 30 days.
- **Revisions:** games have an integer `revision` that changes on every write, including a move to the recycle bin and a restore.
  Single-game responses carry it as a strong `ETag`, such as `ETag: "4"`.
  `PUT` on a game accepts an optional `If-Match`; a stale value changes nothing and returns `412 stale-revision` with the current game and its `ETag`.
  - The error body holds the usual fields and the current [`Game`](#game) as `game`.
  - `If-Match: *` matches any revision; a quoted value that is not a revision, such as `"abc"` or `W/"4"`, never matches; an unquoted value returns `400 invalid-parameter`.
  - The check also covers the `delete` and `undo-delete` bodies.
  Accounts follow the ToDo's server and have no revision; scores and tokens are immutable.
- **Deletion:** games, scores, and accounts are deleted in two steps.
  - A first delete sets `deletion-time`: the item leaves every listing and its owner can restore it from the recycle bin or, for an account, with `undo-delete`.
  - A background job deletes the item for good 30 days after `deletion-time` (`purge-time` in the recycle bin).
  - An owner can delete an item for good at once from the recycle bin; an admin uses the permanent `DELETE` of the resource.
  **[Decided]** Games and scores get the account's recovery period too.
  Rejected: immediate deletion, which leaves an owner no way back after a misclick, and a recycle bin that holds games only, since one wrong click on a leaderboard row would still lose a score.
- **Client version:** clients send `Client-Version: {{client-name}}/{{client-version}}`, such as `hiscores.webapp/0.1.0`.
  A client below its minimum in `min-client-versions` gets `426 upgrade-required` with an `Upgrade` header.
  `GET /api`, `GET /api/status`, `GET /api/version`, and `GET /api/changelog` never return `426`.
  - The `Upgrade` header holds `{{client-name}}/{{minimum-version}}`, such as `hiscores.webapp/0.2.0`.
  - Versions compare by `major.minor.patch`; a label such as `-pre` is ignored.
  - A missing or malformed `Client-Version`, or a client without a minimum, passes.
- **CORS:** the server allows the origins in `CORS_ALLOWED_ORIGINS`, echoes the request origin, and adds `Vary: Origin`.
  - Methods: `GET`, `POST`, `PUT`, `DELETE`, `OPTIONS`.
  - Request headers: `Authorization`, `Content-Type`, `If-Match`, `Client-Version`, `X-Add-Score-Token`.
  - Exposed response headers: `ETag`, `Upgrade`, `Retry-After`.
  - Every API response carries `Vary: Origin`; an origin that is not listed gets no `Access-Control-Allow-Origin`.
  - A preflight `OPTIONS` request needs no credentials and returns `204 No Content`; responses never allow credentials.
- **Throttle:** the server counts the requests of each client address in one-minute windows and allows `RATE_LIMIT_PER_MINUTE` of them, 120 by default.
  A request beyond the limit returns `429 too-many-requests` with a `Retry-After` header holding the seconds until the window ends.
  - The address is the first `X-Forwarded-For` entry; requests without it share one address.
  - The throttle counts every request under `/api`, including preflights, and runs before the version check.
  - Static files are not throttled.

---

## Routes

### Authentication and Sessions

#### Complete a Sign-In
```http
GET /api/auth-token/callback?authorization-code={{authorization-code}}
```
Validates the code that [Auth](https://auth.pellicciotta.com) redirected the browser with, creates the local user on the first sign-in, and returns a one-time passcode; public.

**Notes**
- The first sign-in of any Auth account creates its local user without an invitation (`R1`).
- Each sign-in updates `name` and `email` from Auth and adds the `admin` realm when Auth reports it; sign-in never removes a realm.
- **[Decided]** This route is a `GET` although it writes, because the SPA receives the code in the page address and the ToDo's server does the same.
  Rejected: `POST`, which would differ from the shared contract that `R12` requires.
- A user marked for deletion can sign in, so they can undo the deletion.

**Errors**
- `400 missing-authorization-code`
- `403 sign-in-failed` (Auth rejected the code, or another account already uses the email address Auth reports)

**Response**
`200 OK`
```jsonc
{
  "email": "hilde@example.com",
  "one-time-passcode": "k7Qp2xYw"
}
```

#### Open a Session
```http
POST /api/auth-token
Authorization: Basic {{base64-of-email-and-one-time-passcode}}
```
Exchanges a one-time passcode for a Bearer session token valid for 30 days.

**Notes**
- The passcode works once; it expires after 5 minutes.
- The Basic credentials are the email address and the passcode, joined by a colon and Base64-encoded.
- The reply also sets the cookie `remember-me` to the session token, for 30 days on path `/`.
- A request that carries a valid Bearer session token instead of Basic credentials gets that session back.

**Errors**
- `401 invalid-passcode` (unknown, used, or expired passcode)

**Response**
`200 OK`
```jsonc
{
  "id": 91,
  "user-id": 3,
  "email": "hilde@example.com",
  "bearer-token": "{{token}}",
  "expiration-time": "2026-12-24T10:00:00Z"
}
```

#### Sign Out
```http
DELETE /api/auth-token
Authorization: Bearer {{token}}
```
Revokes the session token of the request and clears the `remember-me` cookie; requires a Registered caller.

**Response**
`204 No Content`

---

### Users

#### List Users
```http
GET /api/users?page=first&page-size=50
Authorization: Bearer {{token}}
```
Lists every user account, ordered by `id`, including accounts marked for deletion; requires the Admin role.

**Notes**
- The Admin Console filters the loaded rows in the browser; the route has no filter parameters.

**Response**
`200 OK`
```jsonc
[
  {
    "id": 3,
    "name": "Hilde Jansen",
    "email": "hilde@example.com",
    "realms": ["owner", "admin"],
    "timezone": "Europe/Amsterdam",
    "creation-time": "2026-11-01T09:00:00Z",
    "last-activity-time": "2026-11-24T10:15:01Z",
    "deletion-time": null,
    "auth-user-id": 912
  }
]
```

#### Get a User
```http
GET /api/users/{{user-id}}
Authorization: Bearer {{token}}
```
Returns one [`UserAccount`](#useraccount); requires Self or Admin, and `me` addresses the caller.

**Errors**
- `404 unknown-user`

**Response**
`200 OK` with a `UserAccount` object.

#### Update a User
```http
PUT /api/users/{{user-id}}
Authorization: Bearer {{token}}
Content-Type: application/json

{
  "name": "Hilde J.", // optional
  "email": "hilde@example.com", // optional
  "timezone": "Europe/Brussels" // optional
}
```
Changes the given fields of an account; requires Self or Admin.

**Notes**
- Only the fields in the body change.
- `name` has 1 to 250 characters, `email` is unique, and `timezone` is an IANA zone.
- A time zone changes only through this route, never as a side effect of a read.
- To mark an account for deletion or undo it, send one of these bodies instead:
  ```jsonc
  { "delete": true, "reason": "Requested by the user" } // reason is optional
  ```
  ```jsonc
  { "undo-delete": true, "reason": "Deletion was a mistake" } // reason is optional
  ```
- Marking sets `deletion-time`, revokes the other sessions of the account, and starts the 30-day recovery period.
  The account keeps its games and scores until the period ends, when the server deletes it permanently.
- An admin cannot mark their own account, so the last admin cannot lock the service out.
- A session that marks its own account stays valid; only the other sessions end.
- A body with no field to change, an unknown field, or `delete` or `undo-delete` beside profile fields returns `400 invalid-body`.

**Errors**
- `404 unknown-user`
- `409 duplicate-email`
- `409 own-admin-account` (an admin marks their own account)
- `409 already-marked` (a repeated `delete`)
- `409 not-marked` (an `undo-delete` of an account that is not marked)

**Response**
`200 OK` with the updated `UserAccount` object.

#### Delete a User Permanently
```http
DELETE /api/users/{{user-id}}
Authorization: Bearer {{token}}
```
Deletes an account at once, with its games, the scores of those games, its notifications, and its tokens; requires the Admin role.

**Notes**
- Scores the user submitted to other games stay, with `player-id` set to `null` and the `player-name` kept.
- An admin cannot delete their own account.

**Errors**
- `404 unknown-user`
- `409 own-admin-account`

**Response**
`200 OK` with a [`Result`](#result) object.

---

### Games

#### List Games
```http
GET /api/games?q={{text}}&owner-id={{user-id}}&page=first&page-size=50
```
Lists games ordered by `name`; public.

**Notes**
- `q` keeps games whose `name` contains the text, ignoring case.
- The order compares names exactly (`utf8mb4_bin`), so capitals come before lowercase letters.
  A bookmark stands for the name of one game; a bookmark of a game that was deleted for good in the meantime returns an empty page.
- `owner-id` keeps the games of one owner and accepts `me` for a Registered caller.
- Games in the recycle bin never appear, and neither do games of an account that is permanently deleted.

**Response**
`200 OK`
```jsonc
[
  {
    "id": 2,
    "name": "Snake",
    "description": "Classic arcade snake", // optional
    "score-count": 25,
    "owner-id": 3,
    "owner-name": "Hilde Jansen",
    "creation-time": "2026-11-20T08:00:00Z",
    "last-update-time": "2026-11-24T10:15:01Z",
    "deletion-time": null,
    "revision": 4
  }
]
```

#### Check Game Name Availability
```http
GET /api/games/name-availability?name={{game-name}}
Authorization: Bearer {{token}}
```
Checks whether a name is available; requires a Registered caller.
- `name` is required and follows the same validation and exact comparison as game creation.
- Deleted games reserve their names until permanent deletion.
- A later creation can still conflict if another request takes the name.

**Errors**
- `400 invalid-parameter` (the name is missing, blank, or longer than 100 characters)

**Response**
`200 OK`
```jsonc
{
  "available": false
}
```

#### Create a Game
```http
POST /api/games
Authorization: Bearer {{token}}
Content-Type: application/json

{
  "name": "Snake",
  "description": "Classic arcade snake", // optional
  "score-count": 25 // optional
}
```
Creates a game owned by the caller; requires a Registered caller.

**Notes**
- `name` has 1 to 100 characters and is unique across all games, deleted ones included, comparing exactly (`utf8mb4_bin`).
- `description` has at most 1000 characters, and an empty text counts as none; `score-count` is an integer from 3 to 1000 and defaults to 25.

**Errors**
- `409 duplicate-game-name`

**Response**
`201 Created` with a [`Game`](#game) object, an `ETag` header, and `Location: /api/games/{{game-id}}`.

#### Get a Game
```http
GET /api/games/{{game-id}}
```
Returns one `Game`; public.

**Notes**
- A game in the recycle bin answers `404` to everyone but its Owner and Admins, who receive it with `deletion-time` set.

**Errors**
- `404 unknown-game`

**Response**
`200 OK` with a `Game` object and an `ETag` header.

#### Update a Game
```http
PUT /api/games/{{game-id}}
Authorization: Bearer {{token}}
If-Match: "4"
Content-Type: application/json

{
  "score-count": 10
}
```
Changes the given fields of a game; requires Owner or Admin.

**Notes**
- Only the fields in the body change; the same limits as on creation apply, and `"description": null` clears the description.
- A game in the recycle bin can be edited by its Owner and by Admins.
- A smaller `score-count` deletes the lowest ranked scores at once; the leaderboard then holds the new top.
- The owner does not change.
- To move a game to the recycle bin or back, send one of these bodies instead:
  ```jsonc
  { "delete": true }
  ```
  ```jsonc
  { "undo-delete": true }
  ```
- A deleted game keeps its scores and tokens; its sharing links stop working until it is restored, since submissions to it return `404 unknown-game`.
- An admin who moves a game of another user to the recycle bin creates a `game-removed` notification for its owner.

**Errors**
- `404 unknown-game`
- `409 duplicate-game-name`
- `409 already-deleted` (a repeated `delete`)
- `409 not-deleted` (an `undo-delete` of a game that is not in the recycle bin)
- `412 stale-revision`

**Response**
`200 OK` with the updated `Game` object and its new `ETag`.

#### Delete a Game Permanently
```http
DELETE /api/games/{{game-id}}
Authorization: Bearer {{token}}
```
Deletes a game for good with its scores and add-score tokens, whether or not it is in the recycle bin; requires the Admin role.

**Notes**
- An owner deletes a game for good from the recycle bin; see [Delete a Game from the Recycle Bin](#delete-a-game-from-the-recycle-bin).
- A game of another user creates a `game-removed` notification for its owner; an admin who deletes their own game creates none.

**Errors**
- `404 unknown-game`

**Response**
`200 OK` with a `Result` object.

---

### Add-Score Tokens

#### List Add-Score Tokens
```http
GET /api/games/{{game-id}}/add-score-tokens?page=first
Authorization: Bearer {{token}}
```
Lists the tokens of a game, oldest first; requires Owner or Admin.

**Notes**
- **[Decided]** Responses always include the `bearer-token` secret, since owners need to copy their sharing link again.
  Rejected: showing the secret once at creation, which forces a revoke and recreate whenever the link is lost.
- The secret never appears in logs.
- Expired tokens are not listed, since an expired token counts as missing; `page`, `page-bookmark`, and `page-size` work as in [Paging](#conventions).

**Response**
`200 OK`
```jsonc
[
  {
    "id": 245,
    "game-id": 2,
    "bearer-token": "{{token}}",
    "creation-time": "2026-11-24T10:00:00Z",
    "last-activity-time": "2026-11-24T10:15:01Z",
    "expiry-time": null // optional
  }
]
```

#### Create an Add-Score Token
```http
POST /api/games/{{game-id}}/add-score-tokens
Authorization: Bearer {{token}}
Content-Type: application/json

{
  "expiry-time": "2027-01-01T00:00:00Z" // optional
}
```
Creates a token that lets its holder submit scores to this game only; requires Owner or Admin.

**Notes**
- Without `expiry-time` the token never expires; a time in the past returns `400 invalid-body`.
- The body may be empty.

**Errors**
- `404 unknown-game`

**Response**
`201 Created` with an [`AddScoreToken`](#addscoretoken) object.

#### Get an Add-Score Token
```http
GET /api/games/{{game-id}}/add-score-tokens/{{token-id}}
Authorization: Bearer {{token}}
```
Returns one `AddScoreToken`; requires Owner or Admin.

**Errors**
- `404 unknown-game`
- `404 unknown-token`

**Response**
`200 OK` with an `AddScoreToken` object.

#### Revoke an Add-Score Token
```http
DELETE /api/games/{{game-id}}/add-score-tokens/{{token-id}}
Authorization: Bearer {{token}}
```
Revokes one token at once; requires Owner or Admin.

**Errors**
- `404 unknown-game`
- `404 unknown-token`

**Response**
`204 No Content`

#### Revoke All Add-Score Tokens
```http
DELETE /api/games/{{game-id}}/add-score-tokens
Authorization: Bearer {{token}}
```
Revokes every token of the game; requires Owner or Admin.

**Notes**
- A game without tokens still returns `204 No Content`, so a repeat is safe.

**Errors**
- `404 unknown-game`

**Response**
`204 No Content`

---

### Scores

#### List Scores
```http
GET /api/games/{{game-id}}/scores?limit={{count}}
```
Lists the ranked top scores of a game, best first; public.

**Notes**
- Ranking follows `R6`: highest score first, then earliest `achievement-time`, then earliest `creation-time`.
- `limit` runs from 1 to 1000 and defaults to the `score-count` of the game.
- Scores in the recycle bin neither rank nor appear.
- A game in the recycle bin is unknown here, also to its owner.

**Errors**
- `400 invalid-parameter` (`limit` is not an integer from 1 to 1000)
- `404 unknown-game`

**Response**
`200 OK`
```jsonc
[
  {
    "id": 12,
    "game-id": 2,
    "game-name": "Snake",
    "player-id": 3, // null for token submissions
    "player-name": "Hilde",
    "score": 400,
    "rank": 1,
    "achievement-time": "2026-11-24T10:15:00.000Z",
    "creation-time": "2026-11-24T10:15:01.250Z",
    "deletion-time": null
  }
]
```

#### Submit a Score
```http
POST /api/games/{{game-id}}/scores
Authorization: Bearer {{token}}
X-Add-Score-Token: {{token}}
Content-Type: application/json

{
  "player-name": "Hilde", // optional for a signed-in user
  "score": 400,
  "achievement-time": "2026-11-24T10:15:00Z" // optional
}
```
Adds a score to the game when it places within the top `score-count`; requires Owner, Admin, or Token.

**Notes**
- A signed-in user sets `player-id` to their own ID, whether or not an `X-Add-Score-Token` came with the request (`R5`).
  `player-name` is then optional and defaults to their account name.
- With only an `add-score` Bearer token, `player-id` is `null` and `player-name` is mandatory.
- `player-name` has 1 to 250 characters; `score` is an integer within ±9007199254740991, the safe range of JSON numbers.
- `achievement-time` defaults to the receive time; a later time is clamped to it.
- A score that ties the lowest kept score and does not rank before it is not kept (`R6`).
- A kept score notifies the owner of the game, unless the owner submitted it; see [Notifications](#notifications).
- **[Decided]** A score that does not place returns `202 Accepted` with no stored resource, not an error, since the submit itself is valid.
  Rejected: `200` or `4xx`, which make well-behaved game clients treat a normal outcome as a failure.
- A signed-in user who is not the owner and has no valid token gets `403 forbidden`; an unknown token gets `401 unauthorized`.
  A token of another game gets `403 forbidden`.
- The body holds no other field than `player-name`, `score`, and `achievement-time`.

**Errors**
- `400 invalid-body` (missing `player-name` without a signed-in user, or `score` out of range)
- `404 unknown-game` (including a game in the recycle bin)

**Response**
`201 Created` with a [`Score`](#score) object, `rank` set, when the score is kept.

`202 Accepted` when it is not kept:
```jsonc
{
  "status": "ignored",
  "rank": 31,
  "score-count": 25
}
```

#### Get a Score
```http
GET /api/games/{{game-id}}/scores/{{score-id}}
```
Returns one `Score` with its current `rank`; public.

**Notes**
- A score in the recycle bin answers `404` to everyone except the Owner of the game, Admins, and the player who submitted and deleted it (while its game is not in the recycle bin), who receive it with `rank` `null` and `deletion-time` set.
- A game in the recycle bin is visible only to its Owner and Admins, along with its scores.

**Errors**
- `404 unknown-game`
- `404 unknown-score`

**Response**
`200 OK` with a `Score` object.

#### Move a Score to the Recycle Bin
```http
DELETE /api/games/{{game-id}}/scores/{{score-id}}
Authorization: Bearer {{token}}
```
Sets the `deletion-time` and deleting user of a score, which moves the lower ranks up; requires the submitting player, Owner, or Admin.

**Notes**
- A signed-in player may delete a score they submitted; deleting your own score notifies nobody.
- When an owner or admin deletes a score of another registered player, that player receives a `score-removed` notification.
- A score that was pruned earlier does not come back when a higher score is deleted.

**Errors**
- `404 unknown-game`
- `404 unknown-score`
- `409 already-deleted`

**Response**
`200 OK` with the `Score` object, whose `rank` is `null` and `deletion-time` is set.

#### Restore a Score
```http
POST /api/games/{{game-id}}/scores/{{score-id}}/restore
Authorization: Bearer {{token}}
```
Takes a score out of the recycle bin and ranks it again; requires the player who deleted it, Owner, or Admin.

**Notes**
- A player may restore a score only when they both submitted and deleted it themselves; a score deleted by the owner or an admin answers `403 forbidden` to the player.
- The score keeps its `achievement-time` and `creation-time`, so it returns to its earlier place unless other scores took it.
- A restore pushes the lowest score beyond `score-count` out for good, as any new score does.

**Errors**
- `404 unknown-game`
- `404 unknown-score`
- `409 not-deleted`
- `409 does-not-place` (`score-count` scores rank above it; it stays in the recycle bin)
- `409 game-deleted` (the game of the score is in the recycle bin; restore the game first)

**Response**
`200 OK` with the restored `Score` object, `rank` set.

#### List Scores of a User
```http
GET /api/users/{{user-id}}/scores?page=first&page-size=50
Authorization: Bearer {{token}}
```
Lists the registered scores of a user across games; requires Self or Admin, and `me` addresses the caller (`R7`).

**Notes**
- Elements are grouped alphabetically by `game-name`, then ordered from highest rank to lowest within a game.
- Only scores that are still kept appear: not pruned scores, not scores in the recycle bin, and not scores of a game in the recycle bin.
- A bookmark names the score at the edge of a page; one whose score left the list since returns `400 invalid-parameter`.

**Errors**
- `404 unknown-user`

**Response**
`200 OK` with an array of `Score` objects.

---

### Recycle Bin

#### List the Recycle Bin
```http
GET /api/recycle-bin
Authorization: Bearer {{token}}
```
Lists the deleted games the caller owns, the deleted scores of the live games the caller owns, and any score the caller submitted and deleted themselves on another owner's live game, newest deletion first; requires a Registered caller.

**Notes**
- An admin sees their own bin here; admins manage other owners' items through the resource routes.
- A score of a deleted game appears with its game, not on its own.

**Response**
`200 OK`
```jsonc
[
  {
    "type": "score",
    "id": 12,
    "game-id": 2,
    "description": "Hilde · 4,200 in Snake",
    "deletion-time": "2026-11-24T10:20:00Z",
    "purge-time": "2026-12-24T10:20:00Z"
  },
  {
    "type": "game",
    "id": 5,
    "game-id": 5,
    "description": "Tetris",
    "deletion-time": "2026-11-20T08:00:00Z",
    "purge-time": "2026-12-20T08:00:00Z"
  }
]
```

#### Restore Recycle Bin Entries
```http
POST /api/recycle-bin/restore
Authorization: Bearer {{token}}
Content-Type: application/json

{
  "entries": [
    { "type": "game", "id": 5 },
    { "type": "score", "id": 12 }
  ]
}
```
Restores several games and scores from the caller's recycle bin in request order; requires a Registered caller.

**Notes**
- Each entry needs `type` (`game` or `score`) and a positive integer `id`; `entries` holds at most 200 items, and duplicates are processed once.
- Each entry applies independently with the caller's bin permissions; failures (`does-not-place`, `not-deleted`, `game-deleted`, `forbidden`, `unknown-game`, `unknown-score`) appear in `failed` without rolling back restored entries.

**Errors**
- `400 invalid-body` (malformed body, unknown field, invalid `type` or `id`, or more than 200 entries)

**Response**
`200 OK`
```jsonc
{
  "games": 1,
  "scores": 1,
  "restored": [
    {
      "type": "game",
      "id": 5
    },
    {
      "type": "score",
      "id": 12
    }
  ],
  "failed": [
    {
      "type": "score",
      "id": 14,
      "code": "does-not-place",
      "message": "The score no longer ranks within the top 25 of the game and stays in the recycle bin"
    }
  ]
}
```

#### Delete Recycle Bin Entries for Good
```http
POST /api/recycle-bin/purge
Authorization: Bearer {{token}}
Content-Type: application/json

{
  "entries": [
    {
      "type": "game",
      "id": 5
    },
    {
      "type": "score",
      "id": 12
    }
  ]
}
```
Deletes several games and scores from the caller's recycle bin for good in request order; requires a Registered caller.

**Notes**
- `entries` follows the same rules as `POST /api/recycle-bin/restore`; `scores` counts both directly purged scores and scores deleted with their purged games.
- Failures (`not-deleted`, `forbidden`, `unknown-game`, `unknown-score`) appear in `failed` without rolling back purged entries.

**Errors**
- `400 invalid-body` (malformed body, unknown field, invalid `type` or `id`, or more than 200 entries)

**Response**
`200 OK`
```jsonc
{
  "games": 1,
  "scores": 4,
  "purged": [
    {
      "type": "game",
      "id": 5
    },
    {
      "type": "score",
      "id": 12
    }
  ],
  "failed": []
}
```

#### Delete a Game from the Recycle Bin
```http
DELETE /api/recycle-bin/games/{{game-id}}
Authorization: Bearer {{token}}
```
Deletes a game in the recycle bin for good, with its scores and add-score tokens; requires the Owner of the game.

**Errors**
- `403 forbidden` (the caller can see the game but does not own it)
- `404 unknown-game`
- `409 not-deleted`

**Response**
`200 OK` with a [`Purged`](#purged) object.

#### Delete a Score from the Recycle Bin
```http
DELETE /api/recycle-bin/scores/{{score-id}}
Authorization: Bearer {{token}}
```
Deletes a score in the recycle bin for good; requires the Owner of its game or the player who submitted and deleted it (while its game is live).

**Errors**
- `403 forbidden`
- `404 unknown-score`
- `409 not-deleted`

**Response**
`200 OK` with a `Purged` object.

#### Empty the Recycle Bin
```http
DELETE /api/recycle-bin?before=2026-11-24T10:00:00Z
Authorization: Bearer {{token}}
```
Deletes for good every entry of the caller's recycle bin (owned deleted games, deleted scores of owned live games, and self-deleted scores on live games) whose `deletion-time` lies before `before`; requires a Registered caller.

**Notes**
- `before` is optional, with any UTC offset; it defaults to the receive time, and a later value is clamped to it.
- A repeat returns zero counts, so clients may retry safely.

**Errors**
- `400 invalid-parameter` (`before` is malformed)

**Response**
`200 OK` with a `Purged` object.

---

### Notifications
The server creates notifications; clients only read and discard them (`R17`).
Each notification has a `source` that names its cause:
- `score-submitted`: a score placed in a game by someone else than its owner.
  Unread notifications of the same game merge into one that counts the new scores.
- `score-removed`: the owner or an admin moved the caller's score to the recycle bin.
- `game-removed`: an admin deleted a game of the caller.
- `account-deletion-reminder`: the caller's account is marked for deletion; sent half-way through the recovery period and one day before it ends.

#### List Notifications
```http
GET /api/notifications
Authorization: Bearer {{token}}
```
Lists the notifications of the caller, newest first; requires a Registered caller.

**Response**
`200 OK`
```jsonc
[
  {
    "id": 88,
    "title": "New score on Snake",
    "message": "Nora scored 4,310 and took rank 1.",
    "type": "info",
    "source": "score-submitted",
    "action-url": "/#/games/2",
    "creation-time": "2026-11-24T10:15:01Z",
    "read-time": null,
    "read": false
  }
]
```

#### Mark Notifications as Read
```http
POST /api/notifications/read
Authorization: Bearer {{token}}
Content-Type: application/json

{
  "ids": [88, 89, 999]
}
```
Sets the `read-time` of several notifications of the caller in request order; requires a Registered caller.

**Notes**
- `ids` holds at most 200 positive integers; duplicates are processed once.
- Notifications already read keep their original `read-time`.
- Unknown identifiers and notifications of other users appear in `failed` with `unknown-notification`, without revealing which exist.

**Errors**
- `400 invalid-body` (missing or malformed `ids`, unknown field, non-positive identifier, or more than 200 identifiers)

**Response**
`200 OK`
```jsonc
{
  "read": [
    {
      "id": 88,
      "title": "New score on Snake",
      "message": "Nora scored 4,310 and took rank 1.",
      "type": "info",
      "source": "score-submitted",
      "action-url": "/#/games/2",
      "creation-time": "2026-11-24T10:15:01Z",
      "read-time": "2026-11-24T10:30:00Z",
      "read": true
    }
  ],
  "failed": [
    {
      "id": 999,
      "code": "unknown-notification",
      "message": "No such notification"
    }
  ]
}
```

#### Discard Notifications
```http
POST /api/notifications/discard
Authorization: Bearer {{token}}
Content-Type: application/json

{
  "ids": [88, 89, 999]
}
```
Deletes several notifications of the caller at once in request order; requires a Registered caller.

**Notes**
- `ids` holds at most 200 positive integers; duplicates are processed once.
- Unknown identifiers and notifications of other users appear in `failed` with `unknown-notification`, without revealing which exist.

**Errors**
- `400 invalid-body` (missing or malformed `ids`, unknown field, non-positive identifier, or more than 200 identifiers)

**Response**
`200 OK`
```jsonc
{
  "discarded": [88, 89],
  "failed": [
    {
      "id": 999,
      "code": "unknown-notification",
      "message": "No such notification"
    }
  ]
}
```

#### Mark a Notification as Read
```http
POST /api/notifications/{{notification-id}}/read
Authorization: Bearer {{token}}
```
Sets the `read-time` of one notification; requires the notification's recipient.

**Errors**
- `404 unknown-notification`

**Response**
`200 OK` with the updated `Notification` object.

#### Discard a Notification
```http
DELETE /api/notifications/{{notification-id}}
Authorization: Bearer {{token}}
```
Deletes one notification at once; requires its recipient.

**Errors**
- `404 unknown-notification`

**Response**
`200 OK` with a `Result` object.

#### Discard All Notifications
```http
POST /api/notifications/clear-all
Authorization: Bearer {{token}}
```
Deletes every notification of the caller.

**Response**
`200 OK` with a `Result` object whose `message` reports the discarded count.

---

### Operations and Diagnostics

#### Describe the API
```http
GET /api
```
Returns the version and every registered route, sorted by `uri-pattern`; public.

**Response**
`200 OK`
```jsonc
{
  "version": "0.1.0",
  "api-end-points": [
    {
      "method": "GET",
      "uri-pattern": "/api/games",
      "description": "List games",
      "realms": []
    }
  ]
}
```

#### Get the Version
```http
GET /api/version
```
Returns the server version without a `v` prefix; public.

**Response**
`200 OK`
```jsonc
{
  "version": "0.1.0"
}
```

#### Get the Status
```http
GET /api/status
```
Returns the health of the server and its database; public, with extra detail for Admin callers.

**Notes**
- `status` is `starting`, `running`, `stopping`, or `stopped`; `environment` is `production`, `test`, or `development`.
- `repository-status` is `connected` or `not connected`; `repository-version` is the active schema version that the database records in `versions`, and `null` while not connected or while the database records no single active version.
- `build-time` is the time the server jar was written, or `unknown` outside a jar.
- `environment` and `base-url` come from the `environment` and `base-url` settings; `base-url` defaults to `http://localhost:{{port}}/api`.
- `logged-in-session-count` appears for Admin callers only, counts the sessions that have not expired, and is `null` when the database cannot answer; the Admin Console overview reads it here.
- The status stays reachable while the server stops, and then reports `stopping`.
- **[Decided]** The status route serves the Admin Console overview; the spec has no separate `GET /api/server`.
  Rejected: a second route that returns the same object, which clients would have to keep in step.
- The response never holds secrets, connection strings, or internal host names.

**Response**
`200 OK`
```jsonc
{
  "name": "Hiscores",
  "version": "0.1.0",
  "build-time": "2026-11-24T09:00:00Z",
  "description": "Top scores across games",
  "environment": "production",
  "base-url": "https://hiscores.pellicciotta.com/api",
  "status": "running",
  "repository-status": "connected",
  "repository-version": "0.1.0",
  "uptime-millis": 86400000,
  "uptime": "1 day",
  "min-client-versions": {},
  "logged-in-session-count": 4 // Admin callers only
}
```

#### Get the Changelog
```http
GET /api/changelog
```
Returns the releases of the `CHANGELOG.md` that ships with the server, newest first; public.

**Notes**
- The Admin Console changelog and the release notes of the SPA Help screen show it.
- The response is never paged.
- `status` is `released` for a heading with `[released: {{date}}]`, `frozen` for one with only a `[{{date}}]` tag, `broken` for one with `[broken]`, and `in-development` for a `-pre` heading without tags.
- Each bullet splits at its first `: ` into `category` and `text`; a bullet without one has the category `Other`.
- `date` is the released date, else the frozen date, as `YYYY-MM-DD`, and `null` when the heading has none; `[broken]` wins over every other tag.
- The server reads the file of the `changelog-file` setting, `CHANGELOG.md` of the working directory by default.

**Errors**
- `404 no-changelog` (the server has no `CHANGELOG.md`)

**Response**
`200 OK`
```jsonc
{
  "releases": [
    {
      "version": "0.1.0-pre",
      "status": "in-development",
      "date": null,
      "entries": [
        {
          "category": "BackEnd",
          "text": "Added the MariaDB schema and the `HiscoreRepository`."
        }
      ]
    }
  ]
}
```

#### Shut Down the Server
```http
DELETE /api/server
Authorization: Bearer {{token}}
X-Shutdown-Token: {{shutdown-token}}
```
Stops the server gracefully after a short delay; requires the Admin role and the shutdown token the server prints at start-up.

**Notes**
- The shutdown token travels in a header, since a query string would end up in logs.
- The server answers `503 server-stopping` to new requests while it stops, except for `GET /api/status`.
- The delay between the `202` answer and the stop is 500 milliseconds.
- The token is random per start, printed once on standard output, and never logged.

**Errors**
- `401 unauthorized` (no session, or the shutdown token is missing or wrong)
- `403 forbidden` (the caller is not an Admin)

**Response**
`202 Accepted`
```jsonc
{
  "status": "stopping"
}
```

#### List Log Entries
```http
GET /api/logs?level=warning&q={{text}}&page=first&page-size=50
Authorization: Bearer {{token}}
```
Lists the recent log entries held in memory, newest first; requires the Admin role.

**Notes**
- `level` keeps entries at that severity or worse, in the order `debug`, `info`, `warning`, `error`.
- `q` keeps entries whose `logger` or `message` contains the text, ignoring case.
- `id` rises with every entry the buffer receives, so paging bookmarks stay valid while old entries drop out; the buffer holds the latest 1000 entries.
- The server redacts every registered secret and the value after `Bearer` before it stores an entry.
- The buffer is fixed in size and old entries drop out; `page=last` returns the oldest entry still held.
- The server never logs a secret, such as a session token, add-score token, passcode, or shutdown token.

**Errors**
- `400 invalid-parameter` (`level` is not `debug`, `info`, `warning`, or `error`)

**Response**
`200 OK`
```jsonc
[
  {
    "id": 1042,
    "creation-time": "2026-11-24T10:15:01Z",
    "severity": "warning",
    "logger": "hiscores.scores",
    "message": "Score of game 2 ignored: rank 31 is beyond score-count 25"
  }
]
```

#### List Tokens
```http
GET /api/tokens?page=first&page-size=50
Authorization: Bearer {{token}}
```
Lists the session and `add-score` tokens of all users and games, expired ones included, newest first; requires the Admin role.

**Notes**
- One-time passcodes never appear, and no element carries a secret.
- `current` is `true` for the token the request uses, so the Admin Console can mark `Your session`.
- `game-id` and `game-name` are set for `add-score` tokens; `user-*` fields are set for session tokens.

**Response**
`200 OK`
```jsonc
[
  {
    "id": 91,
    "type": "session",
    "user-id": 3,
    "user-email": "hilde@example.com",
    "user-name": "Hilde Jansen",
    "game-id": null,
    "game-name": null,
    "current": true,
    "creation-time": "2026-11-24T10:00:00Z",
    "last-activity-time": "2026-11-24T10:15:01Z",
    "expiry-time": "2026-12-24T10:00:00Z",
    "expired": false
  }
]
```

#### Revoke a Token
```http
DELETE /api/tokens/{{token-id}}
Authorization: Bearer {{token}}
```
Revokes any session or `add-score` token at once; requires the Admin role.

**Notes**
- An admin who revokes their own session token is signed out by the next request.

**Errors**
- `404 unknown-token`

**Response**
`200 OK` with a `Result` object.

### Local Review Instance

#### Get the Review Session
```http
GET /__review/session
```
Returns the start identifier of a local review instance; public.

**Notes**
- Only a server started with `--review-session-token` answers; any other server answers `404`, and production refuses the option.
- Such a server also adds `<meta name="hiscores-review" content="on">` to the `index.html` of the web app.
- `start-id` changes at every start of the server; the web app signs in once per `start-id`, so Sign out holds until the next start.
- The answer carries `Cache-Control: no-store`.

**Errors**
- `404` (the server is no review instance)

**Response**
`200 OK`
```jsonc
{
  "start-id": "0f6d5c1e-8f43-4f7a-9d55-3c9d8a2b7e10"
}
```

#### Open a Review Session
```http
POST /__review/session
```
Creates a separate reviewer session in a local review instance; public.

**Notes**
- Signing out revokes only the session opened by that browser.
- The answer carries `Cache-Control: no-store`.

**Errors**
- `404` (the server is no review instance)
- `503` (the configured seed session is unavailable)

**Response**
`200 OK`
```jsonc
{
  "token": "{{review-session-token}}",
  "start-id": "0f6d5c1e-8f43-4f7a-9d55-3c9d8a2b7e10"
}
```

---

## Schemas

### Page
```jsonc
{
  "elements": [],
  "page-size": 50,
  "start-bookmark": "{{bookmark}}", // null when no earlier page exists
  "end-bookmark": "{{bookmark}}" // null when no later page exists
}
```

### Result
```jsonc
{
  "status": "ok",
  "message": "Token #91 has been revoked"
}
```

### Purged
```jsonc
{
  "games": 1,
  "scores": 14
}
```

### UserAccount
```jsonc
{
  "id": 3,
  "name": "Hilde Jansen",
  "email": "hilde@example.com",
  "realms": ["owner", "admin"],
  "timezone": "Europe/Amsterdam",
  "creation-time": "2026-11-01T09:00:00Z",
  "last-activity-time": "2026-11-24T10:15:01Z",
  "deletion-time": null, // set while the account is marked for deletion
  "auth-user-id": 912
}
```

### Game
```jsonc
{
  "id": 2,
  "name": "Snake",
  "description": "Classic arcade snake", // null when absent
  "score-count": 25,
  "owner-id": 3,
  "owner-name": "Hilde Jansen",
  "creation-time": "2026-11-20T08:00:00Z",
  "last-update-time": "2026-11-24T10:15:01Z",
  "deletion-time": null, // set while the game is in the recycle bin
  "revision": 4
}
```

### Score
```jsonc
{
  "id": 12,
  "game-id": 2,
  "game-name": "Snake",
  "player-id": 3, // null for token submissions
  "player-name": "Hilde",
  "score": 400,
  "rank": 1, // null while the score is in the recycle bin
  "achievement-time": "2026-11-24T10:15:00.000Z",
  "creation-time": "2026-11-24T10:15:01.250Z",
  "deletion-time": null // set while the score is in the recycle bin
}
```

### AddScoreToken
```jsonc
{
  "id": 245,
  "game-id": 2,
  "bearer-token": "{{token}}",
  "creation-time": "2026-11-24T10:00:00Z",
  "last-activity-time": "2026-11-24T10:15:01Z",
  "expiry-time": null // null when it never expires
}
```

### Notification
```jsonc
{
  "id": 88,
  "title": "New score on Snake",
  "message": "Nora scored 4,310 and took rank 1.",
  "type": "info", // info or warning
  "source": "score-submitted",
  "action-url": "/#/games/2", // null when the notification has no target
  "creation-time": "2026-11-24T10:15:01Z",
  "read-time": null,
  "read": false
}
```
