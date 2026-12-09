# Data Model Specification

MariaDB relational schema, entity definitions, and leaderboard retention rules for Hiscores (`R6`, `R13`).

---

## Database Overview
- **Engine:** MariaDB 11 LTS (and Cloud SQL MySQL/MariaDB compatible SQL).
- **Character Set and Collation:** `utf8mb4` with `utf8mb4_bin` collation.
- **Naming Convention:** Lowercase `kebab-case` names for all tables, columns, and keys.
- **Timestamps:** Stored in UTC; wire payloads format timestamps as `YYYY-MM-DDTHH:MM:SSZ`.

---

## Entity Relationship Diagram
```text
+---------------------+          +---------------------+          +---------------------+
|        users        | 1      * |        games        | 1      * |       scores        |
|---------------------+<---------+---------------------+--------->+---------------------+
| id (PK)             |          | id (PK)             |          | id (PK)             |
| auth-user-id (UK)   |          | owner-user-id (FK)  |          | game-id (FK)        |
| name                |          | name (UK)           |          | player-id (FK, null)|
| email (UK)          |          | description         |          | player-name         |
| realms              |          | score-count         |          | score               |
| timezone            |          | creation-time       |          | achievement-time    |
| creation-time       |          | last-update-time    |          | creation-time       |
| last-activity-time  |          | deletion-time       |          | deletion-time       |
| deletion-time       |          | revision            |          | deleted-by-user-id  |
+----------+----------+          +---------------------+          +---------------------+
           | 1
           | *
+----------v----------+
|       tokens        |
|---------------------+
| id (PK)             |
| type                |
| user-id (FK, null)  |
| secret (UK, null)   |
| data                |
| creation-time       |
| last-activity-time  |
| expiry-time         |
+---------------------+

+---------------------+
|    notifications    |   users 1 --- * notifications
|---------------------+
| id (PK)             |
| user-id (FK)        |
| type                |
| source              |
| title               |
| message             |
| action-url          |
| creation-time       |
| read-time           |
+---------------------+
```

---

## Table Definitions

### `versions`
Tracks installed and active schema versions (`version`, `major-version`, `minor-version`, `patch-version`, `label`, `info`, `installation-time`, `deletion-time`).

### `users`
Local shadow profiles synchronized from [Auth](https://auth.pellicciotta.com) (`R1`, `R12`).
New Auth accounts are inserted automatically on their first sign-in callback.

| Column               | Type         | Constraints                                                    | Description                                               |
| :------------------- | :----------- | :------------------------------------------------------------- | :-------------------------------------------------------- |
| `id`                 | BIGINT       | PRIMARY KEY, AUTO_INCREMENT                                    | Internal user identifier.                                 |
| `auth-user-id`       | BIGINT       | UNIQUE, NULL                                                   | Subject identifier in Auth.                               |
| `name`               | VARCHAR(250) | NOT NULL                                                       | Display name.                                             |
| `email`              | VARCHAR(250) | UNIQUE, NOT NULL                                               | Primary email address.                                    |
| `realms`             | LONGTEXT     | NULL                                                           | JSON array of realms (`["owner"]`, `["owner", "admin"]`). |
| `timezone`           | VARCHAR(64)  | NOT NULL DEFAULT 'UTC'                                         | Preferred IANA timezone.                                  |
| `creation-time`      | TIMESTAMP    | NOT NULL DEFAULT CURRENT_TIMESTAMP                             | Creation timestamp.                                       |
| `last-activity-time` | TIMESTAMP    | NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP | Last activity timestamp.                                  |
| `deletion-time`      | TIMESTAMP    | NULL                                                           | Soft-deletion marker (30-day grace).                      |

### `tokens`
Stores session tokens, sign-in one-time passcodes, and game-scoped `add-score` sharing tokens (`R1`, `R4`).

| Column               | Type         | Constraints                                                    | Description                                                                           |
| :------------------- | :----------- | :------------------------------------------------------------- | :------------------------------------------------------------------------------------ |
| `id`                 | BIGINT       | PRIMARY KEY, AUTO_INCREMENT                                    | Token identifier.                                                                     |
| `type`               | ENUM(...)    | NOT NULL                                                       | One of `session`, `one-time-code`, `add-score`.                                       |
| `user-id`            | BIGINT       | NULL, FK `users(id)` ON DELETE CASCADE                         | Owning user (`NULL` for `add-score` tokens).                                          |
| `secret`             | VARCHAR(100) | UNIQUE, NULL                                                   | The Bearer value of a `session` or `add-score` token; `NULL` for a one-time passcode. |
| `data`               | LONGTEXT     | NULL                                                           | Payload (JSON `{"game-id": {{game-id}}}` or code).                                    |
| `creation-time`      | TIMESTAMP    | NOT NULL DEFAULT CURRENT_TIMESTAMP                             | Creation timestamp.                                                                   |
| `last-activity-time` | TIMESTAMP    | NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP | Last usage timestamp.                                                                 |
| `expiry-time`        | TIMESTAMP    | NULL                                                           | Optional expiration timestamp.                                                        |

**[Decided]** The `tokens` table holds the Bearer value in a unique `secret` column.
The table had no place for it, and an `add-score` secret must be shown again, so it is stored as issued rather than hashed.
Rejected: a hash of the secret, which cannot be shown again; and `data` for the secret, which has no unique index.
A token whose `expiry-time` has passed counts as missing and is deleted by `purgeExpired`.

### `games`
Registered games (`R2`).

| Column             | Type          | Constraints                                                    | Description                                     |
| :----------------- | :------------ | :------------------------------------------------------------- | :---------------------------------------------- |
| `id`               | BIGINT        | PRIMARY KEY, AUTO_INCREMENT                                    | Game identifier.                                |
| `owner-user-id`    | BIGINT        | NOT NULL, FK `users(id)` ON DELETE CASCADE                     | Owning user identifier.                         |
| `name`             | VARCHAR(100)  | NOT NULL, UNIQUE                                               | Unique game name.                               |
| `description`      | VARCHAR(1000) | NULL                                                           | Human-readable description.                     |
| `score-count`      | INT           | NOT NULL DEFAULT 25, CHECK (`score-count` BETWEEN 3 AND 1000)  | Top scores retained per game.                   |
| `creation-time`    | TIMESTAMP     | NOT NULL DEFAULT CURRENT_TIMESTAMP                             | Creation timestamp.                             |
| `last-update-time` | TIMESTAMP     | NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP | Last update timestamp.                          |
| `deletion-time`    | TIMESTAMP     | NULL                                                           | Set while the game is in the recycle bin.       |
| `revision`         | INT           | NOT NULL DEFAULT 1                                             | Increments on every write; the REST `revision`. |

### `scores`
Leaderboard entries per game (`R5`, `R6`, `R7`).

| Column               | Type         | Constraints                                | Description                                   |
| :------------------- | :----------- | :----------------------------------------- | :-------------------------------------------- |
| `id`                 | BIGINT       | PRIMARY KEY, AUTO_INCREMENT                | Score identifier.                             |
| `game-id`            | BIGINT       | NOT NULL, FK `games(id)` ON DELETE CASCADE | Target game identifier.                       |
| `player-id`          | BIGINT       | NULL, FK `users(id)` ON DELETE SET NULL    | Authenticated submitter, if signed in.        |
| `player-name`        | VARCHAR(250) | NOT NULL                                   | Displayed player name.                        |
| `score`              | BIGINT       | NOT NULL                                   | Numeric score value.                          |
| `achievement-time`   | TIMESTAMP(3) | NOT NULL DEFAULT CURRENT_TIMESTAMP(3)      | When the score was achieved.                  |
| `creation-time`      | TIMESTAMP(3) | NOT NULL DEFAULT CURRENT_TIMESTAMP(3)      | When the score record was created on server.  |
| `deletion-time`      | TIMESTAMP    | NULL                                       | Set while the score is in the recycle bin.    |
| `deleted-by-user-id` | BIGINT       | NULL, FK `users(id)` ON DELETE SET NULL    | User who moved the score to the recycle bin.  |

### `notifications`
Messages the server creates for a user, such as a new score on their game (`R17`).

| Column          | Type          | Constraints                                | Description                                                                             |
| :-------------- | :------------ | :----------------------------------------- | :-------------------------------------------------------------------------------------- |
| `id`            | BIGINT        | PRIMARY KEY, AUTO_INCREMENT                | Notification identifier.                                                                |
| `user-id`       | BIGINT        | NOT NULL, FK `users(id)` ON DELETE CASCADE | Recipient.                                                                              |
| `type`          | ENUM(...)     | NOT NULL                                   | One of `info`, `warning`.                                                               |
| `source`        | ENUM(...)     | NOT NULL                                   | One of `score-submitted`, `score-removed`, `game-removed`, `account-deletion-reminder`. |
| `title`         | VARCHAR(250)  | NOT NULL                                   | Short heading.                                                                          |
| `message`       | VARCHAR(1000) | NOT NULL                                   | Body text.                                                                              |
| `action-url`    | VARCHAR(250)  | NULL                                       | SPA address that the notification opens.                                                |
| `creation-time` | TIMESTAMP     | NOT NULL DEFAULT CURRENT_TIMESTAMP         | Creation timestamp.                                                                     |
| `read-time`     | TIMESTAMP     | NULL                                       | When the recipient read it; `NULL` while unread.                                        |

Each user keeps at most 100 notifications; adding one beyond that deletes the oldest.
Unread `score-submitted` notifications of the same game merge into one whose `message` counts the new scores.

---

---

## Ordering and Retention Rules
- Leaderboard ordering for a game places the highest numeric score first.
- Ties in numeric score are ordered by earliest `achievement-time` first.
- Remaining ties in both score and `achievement-time` are ordered by earliest `creation-time` first.
- When inserting a new score for a game with `score-count = N`:
  - If fewer than `N` scores exist, or the new score ties or beats the `N`-th score, store it and compute its 1-based rank.
  - Prune any stored scores beyond the top `N` (preserving boundary ties or trimming strictly past `N` deterministically per `R6`).
  - If `N` scores already rank strictly above the new score, do not persist it (`202 Accepted`).
- Changing a game's `score-count` to a smaller value prunes excess lower-ranked scores on update.

## Recycle Bin Retention
- Deleting a game, a score, or a user account sets its `deletion-time`; it is hidden but kept (`R18`).
- A background job deletes each item for good once `deletion-time` is 30 days old; the purge time is `deletion-time` plus 30 days.
- A deleted game keeps its scores and tokens untouched, and deleting it for good deletes them with it.
- A deleted score neither ranks nor counts, and records `deleted-by-user-id`. Restoring it clears both `deletion-time` and `deleted-by-user-id`, ranks it again by the ordering rules, and prunes the lowest score beyond `score-count`.
- A signed-in player may delete a score they submitted; they see it in their recycle bin and may restore or purge it only when they are `deleted-by-user-id` and its game is not in the recycle bin.
- A score whose restore would rank beyond `score-count` stays deleted and is reported as not placing.
- A deleted account keeps its games and scores until it is deleted for good; scores it submitted to other games then keep their `player-name` and lose `player-id`.

---

---

## Implementation Notes
- Three scripts under [sql/mysql](../../server/src/main/resources/sql/mysql/) hold the schema: `setup-db.sql` creates it from scratch, `upgrade-db.sql` upgrades an existing database, and `drop-db.sql` removes every table.
- Each statement carries a `-- <X.Y>` comment tag; `SchemaManager` runs only the statements whose tag falls in the version range of the operation, through `SqlExecutor` of `support.java`.
- `Versions` lists the supported versions, and the newest is the codebase version; `VersionsSqlTagCoverageTest` fails when `Versions` and the tags of `upgrade-db.sql` differ.
- The schema records its active version in `versions`: the row whose `deletion-time` is empty. `GET /api/status` reports it as `repository-version`.
- `SchemaManager.setup` creates missing tables and never alters existing ones, so running it again changes nothing.
- `SchemaManager.upgrade` runs the `upgrade-db.sql` blocks after the active version, up to the codebase version, and keeps the data.
  It creates the schema in an empty database, and it refuses a database that has tables but no active version, or a version newer than the codebase.
- The `upgrade-repository` action of the server runs `SchemaManager.upgrade`.
- To change the schema, add a new `Versions` entry, a `-- <X.Y>` block to `upgrade-db.sql`, and the same change to `setup-db.sql`.
- Version `0.1` is the baseline: it folds every schema change made before the first release, including `games.score-count` (formerly `hiscore-count`) and `games.revision`.
  A development database created earlier records version `1.0.0`, which is newer than `0.1`, so `upgrade-repository` refuses it; drop and recreate it.
- Version `0.2` adds `scores.deleted-by-user-id` (`BIGINT NULL`, index `scores-deleted-by-user-id`, foreign key `scores-deleted-by-fk` with `ON DELETE SET NULL`).
- `HiscoreRepository` implements the ordering and retention rules above; `ScoreRanking` holds the same ordering in Java.
- The lowest `id` settles ties that remain after the three ordering keys.
- A new score takes rank `1 + (stored scores that rank before it)`; it is stored only when that rank is at most `score-count`.
  An equal score with a later `achievement-time` ranks after the existing one, so it does not displace the `N`-th score.
- Pruning deletes scores ranked beyond `score-count`; soft-deleted scores neither rank nor count.
- Each change locks the game row first, so concurrent submissions to one game apply one after another.
- `HiscoreRepository` moves games and scores to the recycle bin (`softDeleteGame`, `softDeleteScore`), restores them (`restoreGame`, `restoreScore`), and deletes them for good (`purgeGame`, `purgeScore`, `purgeExpired`). Soft-deleting and restoring a game increment its `revision`; `softDeleteScore` records `deleted-by-user-id` and `restoreScore` clears it.
- `restoreScore` ranks the score again by the ordering rules, with the lowest `id` settling remaining ties; it returns `placed = false` and the rank when that rank exceeds `score-count`, and the score stays deleted. A score of a deleted game cannot be restored until the game is.
- `findScore` returns one score of a game with its game name and current rank, which is `null` in the recycle bin; `scoresOfUser` lists the kept scores of a user, ranked per game with `ROW_NUMBER()` and ordered by game name and rank, and leaves out scores of a game in the recycle bin.
- `Notifier` turns a placed score into a `score-submitted` notification for the game owner (merged per game while unread) and a score moved to the recycle bin into a `score-removed` notification for its registered player; the score routes log a failure and carry on.
- `HiscoreRepository.deletedScores` and `HiscoreRepository.emptyRecycleBin` cover both the deleted scores of the caller's live games and any score on another owner's live game that the caller submitted and deleted (`player-id = userId` and `deleted-by-user-id = userId`); a score of a deleted game leaves with its game and counts in the result.
- Purging a game also deletes its scores and its `add-score` tokens (those whose `data` holds its `game-id`); other token types are untouched.
- `RecycleBinPurger` runs hourly, from the start of the server until it stops.
  It runs `purgeExpired`, deleting games and scores whose `deletion-time` is 30 days old, and then handles the accounts marked for deletion.
- An account whose `deletion-time` is 30 days old is deleted by `UserRepository.deleteExpired`, which rechecks the time under a row lock, so an account restored meanwhile stays.
  It deletes the games of the account with their scores and `add-score` tokens, its notifications, and its tokens; scores it submitted to other games keep their `player-name` and lose `player-id`.
- An account gets an `account-deletion-reminder` notification of type `warning` 15 days and 29 days after its `deletion-time`, once each, with the `action-url` `/#/account/pending-deletion`.
  The titles are `Account deletion in 15 days` and `Account deletion in 1 day`.
  An account first seen after day 29 gets only the second reminder.
- The reminders add no column.
  The job remembers each reminder it sent while it runs, and after a restart `NotificationRepository.existsSince` finds a reminder created since the `deletion-time`, so an account marked again after an undo gets its reminders again.
  A user who discards a reminder and then waits for a restart of the server can get that reminder once more.
- `GameRepository` creates, finds, pages, updates, soft-deletes, restores, and permanently deletes games; every write locks the row, checks an expected `revision` (`StaleRevisionException`), and increments it.
  A taken name raises `DuplicateGameNameException`; a lowered `score-count` prunes in the same transaction; a permanent delete removes the scores (by foreign key cascade) and the `add-score` tokens of the game.
- `UserRepository` creates, finds (by `id`, `email`, or `auth-user-id`), and lists users, changes name and email, and adds a realm once; a taken email or Auth identity raises `DuplicateUserException`.
- `TokenRepository` creates session tokens and `add-score` tokens with a random 256-bit `secret` (URL-safe Base64) and one-time passcodes of 8 letters and digits in `data`.
  `findActiveBySecret` finds only `session` and `add-score` tokens that have not expired; `consumeOneTimeCode` deletes a valid passcode in one statement, so it works once.
  It also lists, finds, and revokes the `add-score` tokens of a game, revokes the sessions of a user, and runs `purgeExpired`.
- `Authenticator` reads `Authorization: Bearer` and `X-Add-Score-Token` into a `Caller`; a missing credential makes the caller public, and an unknown, expired, or wrong-type one answers `401 unauthorized`.
  Its `require` methods apply the roles of the REST API: `401` without the needed credentials and `403` without the role.
  `ApiRouter` authenticates each matched request when it has an `Authenticator`, and `ApiRequest.userId` resolves `me` to the caller.
- A database created before `tokens.secret` existed must be dropped and recreated, like the other `1.0.0` changes above.
- Sessions use UTC (`SET time_zone = '+00:00'`); `achievement-time` and `creation-time` keep millisecond precision.
