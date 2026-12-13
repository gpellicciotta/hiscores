## Technical Specifications

### Purpose
- Reviewers, human or agent, need a local instance with realistic data to check UI work at once.
- Today the local server starts with an empty database, and sign-in needs the real Auth service.
  So a reviewer sees only the signed-out home page, and every e2e spec mocks the API instead.
- One command starts an instance that already holds the review dataset and a signed-in reviewer.
  The data is the same at every start.
- This is the hiscores equivalent of todos.webapp T0452, adapted to a server-backed app.

### Dataset
- File: `scripts/review-dataset.json`, outside `webapp/`, `admin/`, and `server/`, so no image or published site ships it.
- Format: one JSON object with `format-version`, `export-time`, and one array per table.
  - The arrays are `users`, `games`, `scores`, `notifications`, and `tokens`.
  - Keys use the column names of [data-model-spec.md](../../../../docs/specs/data-model-spec.md), such as `owner-user-id`.
  - Rows refer to each other by their `id` values in the file.
  - Follow the `json-guidelines` skill for casing and times.
- All content is invented: no real names, emails, or addresses.
  - Emails use `example.com`.
  - Names are generic, such as "Review User", "Sam Sample", "Board Night", or "Tetromino Sprint".
- Coverage, so most views show something:
  - The review user, with realms `["owner", "admin"]`, so the Admin Console has data too.
  - At least two other users, one soft-deleted with a `deletion-time`.
  - At least six games of the review user, one with a long description and one with each of `score-count` 3 and 1000.
  - At least two games of another user that hold scores by the review user.
  - A game whose leaderboard is full at its `score-count`, a game with tied scores, and a game with no scores.
  - Scores from signed-in players (`player-id`) and from guests (name only), achieved over the past eight weeks.
  - Recycle bin: one deleted game and at least three deleted scores, deleted 1, 15, and 29 days before `export-time`.
    That shows the "last day" and several days-left texts.
  - Notifications: read and unread, one of each `source`, and one merged `score-submitted` message counting several scores.
  - One `add-score` sharing token for a game, with an expiry, so the sharing token view lists it.
- `export-time` anchors all times in the file.
  At load, every time shifts by `now - export-time`, rounded to whole days, so recent data stays recent.
- The file holds no session token; the loader creates one at every start (see Sign-In).

### Loading
- Add `scripts/review_data.py`, a module that `devops.py` imports.
- It reads and checks the dataset, shifts its times, and builds SQL `INSERT` statements for the tables.
  It keeps the file's ids, so `action-url` values in notifications stay valid.
- It loads the dataset into a separate database, `hiscores_review`, in the existing `hiscores-mariadb` container.
  The normal `hiscores` database is never touched.
- Load order at every `review start`:
  1. Start the container with the existing `db_start`.
  2. Drop and recreate `hiscores_review`, and grant the `hiscores` user access.
     Run these as root through `docker exec` with `MARIADB_ROOT_PASSWORD` from `.env/hiscores-local.env`.
     Pass the password through the environment, never on a command line.
  3. Create the schema with the server's `upgrade-repository` action against `hiscores_review`.
  4. Pipe the generated SQL into `mariadb` in the container.
  5. Insert a `session` token for the review user with a fresh random secret and a 30-day expiry.
- Reviewer changes stay in `hiscores_review` until the next `review start`, which restores the dataset.

### Sign-In
- The server gains the option `--review-session-token` (`HISCORES_REVIEW_SESSION_TOKEN`), default none.
  - The server refuses to start with exit code 2 when it is set together with `--environment production`.
  - It is a secret: shown as `***` when listed, never logged.
- With the option set, the server serves:
  - `<meta name="hiscores-review" content="on">` injected into the served `index.html`;
  - `GET /__review/session`, which answers `{"token": ..., "start-id": ...}`; `start-id` changes at every server start.
- Without the option, `/__review/session` answers `404` and `index.html` is served unchanged.
- The web app, when the meta tag is present at boot, calls `/__review/session`.
  - If the stored session has another token, it saves the review token and loads the user with `GET /api/users/me`.
  - It saves the `start-id` in `localStorage`; after Sign out it does not sign in again until the `start-id` changes.
    So the signed-out views stay reviewable.
  - Put this in `auth.js` as one exported function, called from `main.js`.
- The service worker serves a cached `index.html`, so the meta tag can outlive a review run.
  When `/__review/session` fails or answers `404`, the web app does nothing.
- The Admin Console shares the session through `localStorage`; open the web app first, then `/admin`.
- **[Decided]** The session comes from a review-only path, not a token in the URL, which would let any link plant a session.
- **[Decided]** Rejected a local Auth stub: the web app hard-codes the Auth address, so the stub would change production code more.

### Command
- `python scripts/devops.py review start [--port PORT] [--db-port PORT] [--background] [--dataset FILE]`
  - Default port 8090, separate from the dev server's 8080, so its browser storage is separate too.
  - Runs the load order, then starts the server with the `hiscores_review` JDBC URL and the review session token.
  - Prints the URL, and the PID when started with `--background`.
- `python scripts/devops.py review stop` stops a background review server.
- Follow `server start|stop`: reuse `launch_server`, `stop_server`, and `server_environment`.
  Use a separate PID file, so a review server and a dev server can run at the same time.
- Add `review` to `devops help` and to [devops.md](../../../../docs/devops.md).

### Declared Files
- scripts/review-dataset.json (added; not counted)
- scripts/review_data.py (added; not counted)
- scripts/devops.py
- scripts/local_services.py
- scripts/tests/test_review_data.py (added; not counted)
- scripts/tests/test_devops.py
- server/src/main/java/com/pellicciotta/hiscores/server/ServerConfig.java
- server/src/main/java/com/pellicciotta/hiscores/server/WebAppHandler.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerConfigTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/WebAppHandlerTest.java (added; not counted)
- webapp/src/js/auth.js
- webapp/src/js/main.js
- webapp/tests/unit/auth.test.js
- webapp/tests/e2e/review-instance.spec.js (added; not counted)
- docs/devops.md

### Tests
- Unit (pytest): the dataset passes the loader's checks, holds no email outside `example.com`, and covers each listed item.
- Unit (pytest): time shifting moves every time by whole days and keeps their order; a fresh anchor shifts by zero.
- Unit (pytest): the generated SQL keeps file ids and inserts parents before children.
- Unit (pytest): `review start --background` and `review stop` build the right commands, environment, and PID file.
- Unit (JUnit): the review option is refused in production and hidden when listed.
- Unit (JUnit): `/__review/session` and the meta tag exist only with the option.
- Unit (vitest): the review sign-in saves the token once per `start-id` and does nothing on `404`.
- Integration: start `devops review start --background`; at 390 and 1280 px, Games, a leaderboard, Inbox, Recycle bin, and Settings show dataset items.
  The Admin Console shows the dataset's users and games.
- Integration: a reload keeps a change; a restart restores the dataset; `devops server start` shows the empty signed-out home page.
- `review-instance.spec.js` needs Docker and Java; it is skipped unless `HISCORES_REVIEW_URL` names a running review instance.

Completion check: `python scripts/devops.py check` passes, and `review-instance.spec.js` passes against a running `devops review start`.

Size estimate: 10 files, 600 lines

Size note: above the typical line because the combined task spans the scripts, server, and web app; it stays below the large line.
