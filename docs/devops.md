# DevOps Guide

Development environment, versioning, testing, and deployment operations for Hiscores (`R10`, `R11`, `R13`, `R15`).

---

## Development Environment

### Prerequisites
- Java 25 or later.
- Python 3.11 or later.
- Node.js 22.13 or later with `npm`.
- Docker Engine (for the local MariaDB 11 container and container builds).
- The [plan](https://github.com/gpellicciotta/plan) CLI for task tracking.
- A GitHub token with `read:packages`, so Gradle resolves [support.java](https://github.com/gpellicciotta/support.java).
  Set `github.username` and `github.token` in `~/.gradle/gradle.properties`, or `GITHUB_USERNAME` and `GITHUB_TOKEN`.

### Setup
Bootstrap a fresh checkout once:

```bash
python scripts/bootstrap-dev-environment.py
```

It checks the prerequisites, creates `.venv` from [requirements.txt](../scripts/requirements.txt), runs `npm install` in `webapp/` and `admin/`, installs the Playwright browser, and runs `gradlew build`.
Pass `--skip-build` or `--skip-browser` to omit those steps.

Run checks, tests, the local database, or the local server via [devops.py](../scripts/devops.py), built on [support.python](https://github.com/gpellicciotta/support.python):

```bash
python scripts/devops.py lint
python scripts/devops.py test
python scripts/devops.py test --slow
python scripts/devops.py check
python scripts/devops.py db start
python scripts/devops.py server start
```

| Action                       | Runs                                                                                       |
| :--------------------------- | :----------------------------------------------------------------------------------------- |
| `lint`                       | `lint-markdown`, Ruff, Spotless, Checkstyle, ESLint, and the design conformance check.     |
| `test`                       | Java unit tests, web app and Admin Console unit tests, and script tests.                   |
| `test --slow`                | Slow Java tests and the Playwright browser tests of both apps.                             |
| `check`                      | `lint`, every test suite, and the full Gradle build.                                       |
| `db start`, `stop`, `status` | Create or start, stop, or inspect the `hiscores-mariadb` container.                        |
| `db reset --yes`             | Remove the container and its data volume.                                                  |
| `server start`               | Start the database, build the server, and run it on port 8080; `--background` detaches it. |
| `server stop`, `status`      | Stop a background server, or query `GET /api/status`.                                      |

### Local Database
- `db start` runs the `mariadb:11` image as `hiscores-mariadb` with `utf8mb4` and the `utf8mb4_bin` collation (`R13`).
- The container listens on `127.0.0.1:3306` (`--port` changes it) and keeps its data in the `hiscores-mariadb-data` volume.
- On first use, it generates random passwords into `.env/hiscores-local.env`; Git ignores that file, and no command line shows the passwords.
- `db start` does not create the schema; the `upgrade-repository` server action creates an empty database at the latest version, or upgrades an older one and keeps its data.
- The scripts `setup-db.sql`, `upgrade-db.sql`, and `drop-db.sql` live in [sql/mysql](../server/src/main/resources/sql/mysql/) and follow the [data model](specs/data-model-spec.md).
- A database created before the `0.1` baseline records version `1.0.0`; `upgrade-repository` refuses it, so run `db reset --yes` and upgrade again.

### Configuration
The server resolves each setting from the first source that provides it: a command-line option, an environment variable, then the default.
Empty environment variables count as unset.
Configuration files are not supported yet.

| Option                    | Environment variable             | Default                                  | Description                                                                                                       |
| :------------------------ | :------------------------------- | :--------------------------------------- | :---------------------------------------------------------------------------------------------------------------- |
| `--port`                  | `HISCORES_PORT`                  | `8080`                                   | TCP port to listen on.                                                                                            |
| `--db-jdbc-url`           | `HISCORES_DB_JDBC_URL`           | `jdbc:mariadb://localhost:3306/hiscores` | JDBC URL of the MariaDB database.                                                                                 |
| `--db-user`               | `HISCORES_DB_USER`               | `hiscores`                               | Database user.                                                                                                    |
| `--db-password`           | `HISCORES_DB_PASSWORD`           | none                                     | Database password; a secret, shown as `***` when listed.                                                          |
| `--webapp-dir`            | `HISCORES_WEBAPP_DIR`            | `webapp/src`                             | Directory served at `/`, with `index.html` as SPA fallback.                                                       |
| `--admin-dir`             | `HISCORES_ADMIN_DIR`             | `admin`                                  | Directory served at `/admin` when it exists.                                                                      |
| `--cors-allowed-origins`  | `HISCORES_CORS_ALLOWED_ORIGINS`  | none                                     | Comma-separated origins allowed to call the API from a browser, such as `https://hiscores.example`.               |
| `--rate-limit-per-minute` | `HISCORES_RATE_LIMIT_PER_MINUTE` | `120`                                    | Requests per minute and client address before `429 too-many-requests`.                                            |
| `--min-client-versions`   | `HISCORES_MIN_CLIENT_VERSIONS`   | none                                     | Comma-separated `{{client-name}}={{version}}` minimums, such as `hiscores.webapp=0.2.0`; older clients get `426`. |
| `--auth-base-url`         | `HISCORES_AUTH_BASE_URL`         | `https://auth.pellicciotta.com`          | Origin of Auth, which validates the authorization codes of sign-in.                                               |
| `--auth-app-name`         | `HISCORES_AUTH_APP_NAME`         | `hiscores`                               | Name of this application in Auth.                                                                                 |
| `--auth-app-secret`       | `HISCORES_AUTH_APP_SECRET`       | none                                     | Secret of this application in Auth; a secret, shown as `***` when listed. Sign-in fails with `403` without it.    |
| `--environment`           | `HISCORES_ENVIRONMENT`           | `development`                            | `production`, `test`, or `development`, as `GET /api/status` reports it.                                          |
| `--base-url`              | `HISCORES_BASE_URL`              | `http://localhost:{{port}}/api`          | Public URL of the API, as `GET /api/status` reports it.                                                           |
| `--changelog-file`        | `HISCORES_CHANGELOG_FILE`        | `CHANGELOG.md`                           | Changelog that `GET /api/changelog` serves; the distribution ships it at its root.                                |

The server counts requests per client address from the first `X-Forwarded-For` entry that the proxy in front of the server sets.
Without that header, all requests share one address, because the HTTP layer does not expose the socket address.
`cors-allowed-origins` needs the web app origin whenever the web app runs on another origin than the API; the Admin Console shares the API origin and needs none.

Local development secrets come from `.env/hiscores-local.env`, which `server start` passes to the server as `HISCORES_*` variables.
Production secrets belong in GCP Secret Manager and reach the container as environment variables.

`start` prints a random shutdown token once, and `DELETE /api/server` needs it in the `X-Shutdown-Token` header next to an Admin session.
The token changes with every start, and the server never writes it to the log.

Server actions: `start`, `test-db-connectivity`, `upgrade-repository`, `version`, and `help`; run `server/build/install/hiscores/bin/hiscores help` after `gradlew :server:installDist`.
Exit codes: `0` success, `1` operational error, `2` invalid arguments.

### Layout
- `server/`: Java 25 Gradle module; `gradle.properties` holds the version for all manifests.
- `webapp/`: vanilla ES module SPA generated from support.webapp v0.6.0 with the `bright` look; `src/` is the web root and `src/vendor/design/` the vendored design system.
- `admin/`: Admin Console web root, served at `/admin`, with its own `package.json`, tests, and `design.json`.
  It vendors the `neutral` look of support.webapp v0.6.0 into `vendor/design/` and imports the sign-in and API modules of the web app from `/js/`, so it needs the web app at the site root.
  Its page loads files by absolute `/admin/...` URLs, because the server answers both `/admin` and `/admin/`.
  `npm run serve` in `admin/` serves both apps like the server does, at `http://127.0.0.1:4174/admin/`.
- `scripts/`: Python devops and bootstrap scripts with their tests in `scripts/tests/`.

---

## Versioning and Releasing

### Updating Versions
- [CHANGELOG.md](../CHANGELOG.md) and Gradle/package manifests track the project semantic version in lockstep, starting from `v0.1.0-pre`.
- Let `plan tasks stop {{task-id}} --status completed` increment the patch version automatically; never edit patch numbers by hand.

### Making a Release
Preview and cut a release using [devops.py](../scripts/devops.py):

```bash
python scripts/devops.py release --dry-run
python scripts/devops.py release --yes
```

---

## Test Environments
- Local unit tests use stub database probes; the slow `MariaDbIntegrationTest` runs against the local container when `HISCORES_TEST_DB_JDBC_URL` is set, with `HISCORES_TEST_DB_USER` and `HISCORES_TEST_DB_PASSWORD`.
- The slow repository tests set up the schema with `SchemaManager` and add rows with unique names, so they are safe on a development database.
- The slow `MysqlUpgradeIntegrationTest` drops every table, so it runs only when `HISCORES_TEST_DB_ALLOW_DROP=true` confirms that the database holds nothing worth keeping.
- End-to-end browser tests run with Playwright against the web app and mocked or local [Auth](https://auth.pellicciotta.com) endpoints.


---

## Web App Sign-In
The SPA signs users in through [Auth](https://auth.pellicciotta.com) with the relying-party name `hiscore`:
1. **Start:** the Sign in button saves a random `state` and the current route in `sessionStorage` and sends the browser to `https://auth.pellicciotta.com/sign-in` with `app-name`, `app-redirect-url`, and `app-state`.
2. **Return:** Auth redirects to `{{app-origin}}/#/auth-callback?authorization-code={{code}}&state={{state}}`.
   The SPA removes the code from the address at once and refuses a `state` that differs from the saved one.
3. **Session:** `GET /api/auth-token/callback` trades the code for a one-time passcode, `POST /api/auth-token` trades that for a 30-day Bearer token, and `GET /api/users/me` loads the user.
4. **Storage:** the session lives in `localStorage` under `hiscores.session` until it expires, the user signs out, or the server answers `401`, which shows a session-expired banner.
5. **Sign out:** `DELETE /api/auth-token` revokes the token, then the SPA forgets it.

The Playwright tests in [auth.spec.js](../webapp/tests/e2e/auth.spec.js) replace Auth and the server routes with mocks.

---

## Admin Console Sign-In
The Admin Console signs in through the same [Auth](https://auth.pellicciotta.com) flow as the web app, with the relying-party name `hiscore`.
Both apps share the origin, so they share the session in `localStorage` under `hiscores.session`: signing in to one signs in to the other.
The Admin Console sends `Client-Version: hiscores.admin/{{version}}`.

1. **Start:** Sign in sends the browser to Auth with `app-redirect-url` set to the Admin Console address plus `#/auth-callback`, and the current route is saved to come back to.
2. **Return:** the console takes the code out of the address, checks `state`, and finishes as the web app does.
3. **Check:** a user whose `realms` lack `admin` sees an access-denied notice with a link back to `/`; a signed-out visitor sees a Sign in prompt.
4. **Sign out:** `DELETE /api/auth-token` revokes the token and the console forgets it. A `401` from any call ends the session the same way.

The relying-party registration of `hiscore` on Auth must accept the `/admin/` return address.
That cannot be tested here, because the Playwright tests in [console.spec.js](../admin/tests/e2e/console.spec.js) replace Auth with a mock.

---

## Production Environments
- **Compute:** Google Cloud Run container running the Java 25 server and serving `webapp/` and `admin/`.
- **Database:** Managed Cloud SQL MariaDB/MySQL instance (`hiscore` schema).
- **Identity:** Relying-party registration `hiscore` on [Auth](https://auth.pellicciotta.com) with secret stored in GCP Secret Manager.

---

## Pushing to Production
Deploy a tagged release with `scripts/devops.py deploy` after explicit operator approval:

```bash
python scripts/devops.py deploy v{{version}} --dry-run
python scripts/devops.py deploy v{{version}} --yes
```
