# Versioned Changes

A summarized overview of all changes, per version of this project.

> Entries will be added in reverse chronological order, with the most recent at the top.
>
> Areas used are `BackEnd`, `FrontEnd`, `DevEx`, `DevOps`, `CLI`, `Config`, `Docs`, and `Security`.

---

## v0.3.1-pre
- DevOps: Fixed production losing its database by letting the driver fetch the server's public key when the sign-in cache is empty.

## v0.3.0 [released: 2026-12-13]
- FrontEnd: Drew Help in the user and visitor menus with the circled question mark that Todos uses.
- FrontEnd: Titled the Admin Console `Admin Console`, as Auth does, in its top bar, gate pages, and browser tab.
- FrontEnd: Gave menu items a Todos-clear hover ground and no link underline, Admin Console the Auth shield, and Settings Account first.
- Docs: Added the [implementor FAQ](docs/implementor-faq.md) on submitting scores by script, missing admin features, and review sign-in.
- FrontEnd: Fixed the Recycle bin redraw at midnight, which closed an open row question and moved the focus to its checkbox.
- DevOps: Added `devops.py review start|stop`, which serves a local instance on port 8090 preloaded with an invented review dataset.
- BackEnd: Added the `--review-session-token` option, which signs a review instance's web app in without Auth and is refused in production.
- FrontEnd: Rebuilt the Recycle bin on Todos with find, type filter, checkboxes, days left, batch restore and delete, and Empty in its menu.
- FrontEnd: Rebuilt the Inbox on Todos with a sticky selection toolbar, Open-only cards, batch mark read and discard, and live refresh.
- FrontEnd: Renamed Account to Settings, added visitor appearance controls, and aligned Help release notes with the shared renderer.
- FrontEnd: Updated score submission, game editing, and sharing token views to match the reviewed layouts.
- FrontEnd: Moved leaderboard actions into its menu and added score deletion with Undo.
- BackEnd: Added a registered-user game name availability check that includes deleted games.
- FrontEnd: Added bottom search-and-add bars with retry controls to Games and My games, opening each new game's editor.
- Docs: Moved the web app utility view close button into the top bar before the account button, following Todos.
- Docs: Redrew web app wireframes and updated the visual style guide for Todos patterns and review decisions.
- DevEx: Capped Vitest at two workers per run to reduce machine load; override with `VITEST_MAX_WORKERS`.
- DevEx: Capped Playwright at two workers per run to reduce machine load; override with `PW_WORKERS`.
- BackEnd: Allowed players to delete and restore their own scores, and added batch recycle bin and notification routes.
- BackEnd: Added schema version `0.2`, whose `upgrade-repository` adds the nullable column `scores.deleted-by-user-id`; existing rows stay.
- Docs: Recorded the owner's web app review decisions of 2026-12-09, which follow the Todos UI patterns.
- FrontEnd: Added the Todos side bar toggle, rail, resize, owned games, view menu slot, close button, and visitor menu.
- DevOps: Fixed `devops.py versions {{version}}`, which left the web app and Admin Console manifests and `Client-Version` constants at the old version, so the next release check failed: it now sets them too.

## v0.2.0 [released: 2026-12-09]
- FrontEnd: Adopted the support.webapp Hiscores hexagon favicons, 32 px top-bar logo, install icons, theme-color, and manifest.
- FrontEnd: Added the web app user menu, admin-only sidebar link, right-aligned top bar actions, and unread notification bell.
- FrontEnd: Added the web app Help view at `#/help` with usage guides, FAQ, version info, and per-release changelog cards.
- FrontEnd: Added the web app Inbox at `#/inbox` on the design system inbox pattern: each notification is a card with a gap between cards, showing its title, message, relative time, and an Unread mark; Open marks it read with `POST /api/notifications/{{notification-id}}/read` and follows its `action-url`, Mark read, Discard, and bulk selection act on cards, and Clear all sits in a Danger zone behind a confirmation; `notifications.js` exports the unread count helpers for the bell of the shell.
- FrontEnd: Added the web app Recycle bin at `#/bin`, linked from the account menu: it lists deleted games and scores with their deletion and purge days and a type filter, restores a game with `undo-delete` and a score with its restore route (a score that no longer places stays and shows a toast), deletes one entry for good after an inline confirmation, and empties the bin from a Danger zone after a dialog.
- FrontEnd: Added the web app sharing token manager at `#/games/{{game-id}}/tokens` for owners and administrators: it lists the add-score tokens newest first with their sharing links `#/games/{{game-id}}?token={{token}}` and a Copy link button that returns the focus and confirms in a toast, creates a token with an optional expiry time, revokes one after an inline confirmation, and revokes all in a Danger zone; the game editor and My games link to it.
- FrontEnd: Added the web app game editor at `#/games/new` and `#/games/{{game-id}}/edit` (create with `POST /api/games`, edit with `PUT` and `If-Match`, `409 duplicate-game-name` on the Name field, `412 stale-revision` with Load latest, a confirmation before a lower score count prunes scores, and Delete game in a Danger zone that moves the game to the recycle bin with Undo), a New game button on My games (a round floating button on phones), and an Edit link per game.
- FrontEnd: Added the web app Account view at `#/account` with Profile (name and email read-only, time zone saved with `PUT /api/users/me`), Appearance (theme), Session (Sign out, now offered only there), and Danger zone cards, with the mark-for-deletion confirmation, the 30-day recovery notice, and Undo deletion; replaced `#/settings`, and the account menu now links to Account.
- FrontEnd: Fixed the Admin Console tables, where a name link sat below the text line of its row and indented from its column header because the shared link button reserves a 44 px touch target; links in table cells now take no extra padding or height.
- Docs: Added the Admin Console entry at the bottom of the web app sidebar for administrators to the wireframes.
- DevOps: Fixed `devops.py deploy` on Windows, where `gcloud.cmd` read the `|` of the `^|^` environment delimiter as a pipe: `--set-env-vars` is now a plain comma-separated list, and a value with a comma or shell metacharacter is refused.

## v0.1.1 [released: 2026-12-08]
- DevOps: Fixed the release pipeline, which left `webapp/package.json` and `admin/package.json` at the old version at the tag so that CI failed: `devops.py release` now syncs both manifests and their `Client-Version` constants when it freezes and when it opens the next version, and attaches only the JARs of the released version.

## v0.1.0 [released: 2026-12-08]
- DevOps: Fixed `devops.py gcp-setup --credentials`, whose `gcloud sql users create --prompt-for-password` failed because only `set-password` has that flag: it now creates the user and then sets the password at a hidden prompt, and treats every wording of an existing resource, including Cloud SQL's `database exists`, as already set up.
- Config: Renamed the relying-party name that the web app and the production deploy send to Auth from `hiscore` to `hiscores`, so it matches the project name, the server default, and the Auth registration `Hiscores`.
- DevEx: Fixed `TokenRepositoryIntegrationTest.countActiveSessions`, which failed on a database holding sessions left by other tests of its class, by asserting the increase in the count instead of an absolute count.
- BackEnd: Extended `RecycleBinPurger` to delete accounts for good 30 days after their `deletion-time` (games, scores, tokens, and notifications go with them; scores in other games keep their `player-name` and lose `player-id`), to send each account an `account-deletion-reminder` notification at day 15 and day 29, once each, and started the job with the server.
- DevOps: Added the Cloud Run image (`server/Dockerfile` and the `dockerBuildContext` Gradle task), `devops.py deploy` (image, `hiscores-upgrade` job, database upgrade, service, traffic, `GET /api/status` check with rollback), and the manual `deploy.yml` workflow with keyless Workload Identity Federation.
- DevOps: Added `devops.py gcp-setup`, a repeatable and dry-runnable setup of the Docker repository, service accounts, the Cloud SQL database and user, and the Secret Manager secrets `HISCORES_DB_PASSWORD` and `HISCORES_AUTH_APP_SECRET`, with secret values read from hidden prompts.
- Config: Added JNA to the server and `--enable-native-access` to its start script, so the `localSocket` JDBC option reaches Cloud SQL through `/cloudsql`; documented the production settings in [devops.md](docs/devops.md).
- BackEnd: Replaced `schema.sql` and `SchemaInstaller` with `setup-db.sql`, `upgrade-db.sql`, `drop-db.sql`, `Versions`, and `SchemaManager`, folded all schema changes into baseline version `0.1` (databases created earlier record `1.0.0` and must be recreated), added the `upgrade-repository` server action, and made `GET /api/status` report the active version from the `versions` table.
- FrontEnd: Added the Admin Console screens at `/admin`: Overview with a 30-second status poll, Users with a profile editor, mark for deletion, undo, and permanent delete, Games with a details panel and permanent delete, Tokens with revocation, Logs filtered by level and text in the browser, and the Changelog; and added `listTokens`, `revokeToken`, and `listLogs` to the API client.
- BackEnd: Added the operations routes: `GET /api/status` in its documented shape with `logged-in-session-count` for admins, `GET /api/changelog` from `CHANGELOG.md`, `DELETE /api/server` with the start-up `X-Shutdown-Token` and `503 server-stopping` while it stops, and `GET /api/logs` over a 1000-entry in-memory buffer with `level`, `q`, and paging that never holds a secret.
- Config: Added the `environment`, `base-url`, and `changelog-file` settings, documented in [devops.md](docs/devops.md).
- FrontEnd: Added the web app views Leaderboard (`#/games/{{game-id}}`, with a Show list), score submission with a sharing link (`#/games/{{game-id}}?token={{token}}`) or as the signed-in owner (`#/games/{{game-id}}/add-score`), My games, and My scores with paging, linked the dashboard games to their leaderboards, and added the sidebar and bottom navigation for signed-in users.
- BackEnd: Added the notification routes under `/api/notifications`: list the caller's notifications newest first, mark one as read, discard one, and discard all, where an unknown or foreign id answers `404 unknown-notification`.
- BackEnd: Added the recycle bin routes under `/api/recycle-bin`: list the deleted games and scores the caller owns with `purge-time`, delete a game or a score for good (`403`, `404`, `409 not-deleted`), and empty the bin in one transaction with an optional `before`.
- BackEnd: Added the score routes: the ranked list with `limit`, submit with `201` or `202 Accepted` for a score that does not place (by owner, admin, an `add-score` token, or a session plus `X-Add-Score-Token`), get, move to the recycle bin, restore with `409 does-not-place`, and the paged scores of a user, with `score-submitted` (merged per game) and `score-removed` notifications.
- BackEnd: Added the add-score token routes under `/api/games/{{game-id}}/add-score-tokens`: paged list, create with an optional future `expiry-time`, get, revoke one, and revoke all, for the game owner or an admin, with the `bearer-token` secret in every answer and none in logs.
- BackEnd: Added `GameRepository` and the game routes `GET` and `POST` of `/api/games`, and `GET`, `PUT`, and `DELETE` of `/api/games/{{game-id}}`: the `revision` as a strong `ETag`, `If-Match` with `412 stale-revision` that returns the current game, `409 duplicate-game-name`, `delete` and `undo-delete` for the recycle bin, a lowered `score-count` that prunes scores, a name-ordered list with `q`, `owner-id`, and paging, and a `game-removed` notification when an admin removes the game of another user.
- BackEnd: Added the user routes `GET /api/users`, `GET`, `PUT`, and `DELETE` of `/api/users/{{user-id}}`: profile updates, `delete` and `undo-delete` that revoke the other sessions, and a permanent delete that keeps scores of other games with their `player-name` and no `player-id`.
- BackEnd: Added the admin token routes `GET /api/tokens` and `DELETE /api/tokens/{{token-id}}`, which list session and `add-score` tokens newest first with `current` and `expired`, never a secret or passcode.
- BackEnd: Added keyset paging with `page`, `page-bookmark`, and `page-size` (default 50, maximum 200) for the users and tokens lists.
- BackEnd: Added the sign-in routes `GET /api/auth-token/callback`, `POST /api/auth-token`, and `DELETE /api/auth-token` on `auth-client-java` 3.0.0: the first sign-in creates the user, each sign-in updates `name` and `email` and adds the `admin` realm, a one-time passcode works once for 5 minutes, and a session lasts 30 days with the `remember-me` cookie.
- Config: Added the `auth-base-url`, `auth-app-name`, and `auth-app-secret` settings, and wired the `Authenticator` into the API router.
- BackEnd: Added `UserRepository` and `TokenRepository` for users, session tokens, one-time passcodes, and `add-score` tokens, with a unique `tokens.secret` column; expired tokens count as missing.
- BackEnd: Added the `Authenticator` that turns `Authorization: Bearer` and `X-Add-Score-Token` into a `Caller` and enforces the Public, Registered, Owner, Self, Admin, and Token roles with `401` and `403`, and resolved `me` in `{{user-id}}` through `ApiRequest.userId`.
- BackEnd: Added the REST request policies: CORS with `Vary: Origin` and a `204` preflight, `426 upgrade-required` with an `Upgrade` header for clients below `min-client-versions`, and the per-address throttle with `429 too-many-requests` and `Retry-After`.
- Config: Added the `cors-allowed-origins`, `rate-limit-per-minute` (default 120), and `min-client-versions` settings, documented in [devops.md](docs/devops.md) and the REST API Conventions.
- FrontEnd: Added the Admin Console skeleton at `/admin` on support.webapp with the `neutral` look: sidebar, top bar with the account menu, the six routes, Auth sign-in, sign-out, and an access-denied notice. Its screens are placeholders.
- FrontEnd: Made the web app service worker leave `/admin` to the network, and let `createApiClient` take a `clientName`, so the Admin Console sends `Client-Version: hiscores.admin/0.1.0`.
- DevEx: Made `lint`, `test`, `test --slow`, and the bootstrap cover `admin/` as well as `webapp/`, and showed the Admin Console wireframes in the neutral look.
- FrontEnd: Added the SPA shell with a hash router, a top bar with Sign in or an account menu, a Games dashboard with search, and Settings with the theme switch.
- FrontEnd: Added the Auth sign-in flow with a random `state` check, a 30-day session kept in `localStorage`, sign-out, and a session-expired banner.
- FrontEnd: Added the API client with one method per REST route, `Client-Version`, Bearer and sharing-token credentials, `If-Match`, and `ApiError`.
- Docs: Added the web app sign-in flow to [devops.md](docs/devops.md) and the `row-meta` component to the [visual style guide](docs/specs/visual-style-guide.md).
- BackEnd: Added the REST routing core: `ApiRouter` with `{{placeholder}}` patterns, JSON error bodies with codes, `ApiRequest` helpers, and `GET /api` listing every route; unknown paths answer a JSON 404 and wrong methods a JSON 405.
- BackEnd: Added the `notifications` table and `NotificationRepository` with create, list, read, discard, and clear-all, merging of unread `score-submitted` notifications per game, and the 100-per-user cap.
- BackEnd: Added recycle bin operations to `HiscoreRepository` (soft delete, restore with re-ranking and not-placing report, purge) and the hourly `RecycleBinPurger` job for the 30-day retention.
- BackEnd: Renamed the `games.hiscore-count` column and its Java names to `score-count`, and added the `games.revision` column, default 1, for `ETag` and `If-Match`.
- BackEnd: Added the MariaDB schema (`schema.sql`, `SchemaInstaller`) and `HiscoreRepository` with score ranking, cutoff pruning, and `score-count` shrinking.
- Docs: Added project requirements, MariaDB data model, REST API, and Admin Console specifications.
- BackEnd: Added the `server/` Gradle module with `ServerConfig`, a command line, `GET /api/version`, `GET /api/status`, and static serving of the web app at `/` and the Admin Console at `/admin`.
- DevOps: Added `scripts/devops.py` with `lint`, `test`, `check`, `db`, and `server` actions, and `scripts/bootstrap-dev-environment.py`.
- DevOps: Added a local MariaDB 11 container with `utf8mb4_bin` collation and git-ignored generated credentials in `.env/hiscores-local.env`.
- FrontEnd: Added the `webapp/` skeleton generated by support.webapp v0.6.0 with the `bright` look, a Games home screen, and a live server status line.
- Docs: Added the configuration reference and local run instructions to [devops.md](docs/devops.md), and the [visual style guide](docs/specs/visual-style-guide.md).
