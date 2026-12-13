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
python scripts/devops.py review start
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
| `review start`, `stop`       | Start a local review instance with the invented review dataset on port 8090, or stop it.   |
| `deploy {{version}}`         | Deploy a released version to Cloud Run; see Pushing to Production.                         |
| `gcp-setup`                  | Prepare the GCP project once: registry, accounts, database, secrets, and GitHub access.    |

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
| `--review-session-token`  | `HISCORES_REVIEW_SESSION_TOKEN`  | none                                     | Session that a review instance hands to its web app; a secret, never logged, and refused in `production`.         |

The server counts requests per client address from the first `X-Forwarded-For` entry that the proxy in front of the server sets.
Without that header, all requests share one address, because the HTTP layer does not expose the socket address.
`cors-allowed-origins` needs the web app origin whenever the web app runs on another origin than the API; the Admin Console shares the API origin and needs none.

Local development secrets come from `.env/hiscores-local.env`, which `server start` passes to the server as `HISCORES_*` variables.
Production secrets belong in GCP Secret Manager and reach the container as environment variables (see [Configuration in Production](#configuration-in-production)).

`start` prints a random shutdown token once, and `DELETE /api/server` needs it in the `X-Shutdown-Token` header next to an Admin session.
The token changes with every start, and the server never writes it to the log.

Server actions: `start`, `test-db-connectivity`, `upgrade-repository`, `version`, and `help`; run `server/build/install/hiscores/bin/hiscores help` after `gradlew :server:installDist`.
Exit codes: `0` success, `1` operational error, `2` invalid arguments.

### Review Instance
Reviewers, human or agent, check UI work on a local instance that already holds realistic data and a signed-in user:

```bash
python scripts/devops.py review start --background
python scripts/devops.py review stop
```

- `review start` builds the server and serves the apps on `http://localhost:8090/`; `--port` changes the port.
  `--db-port` and `--background` work as for `server start`, and `--dataset {{file}}` loads another dataset.
- At every start it reloads [review-dataset.json](../scripts/review-dataset.json) into the `hiscores_review` database of the `hiscores-mariadb` container:
  1. Start the container.
  2. Drop and recreate `hiscores_review` as root, and grant the `hiscores` user access.
  3. Create the schema with `upgrade-repository`.
  4. Insert the dataset with its ids, and a new 30-day session of `review@example.com`.
- Changes stay until the next `review start`; the `hiscores` database of `server start` is never touched.
- The web app signs the reviewer in without Auth; open it first, then `/admin`, which shares its session.
  After Sign out it stays signed out until the next start, so the signed-out views stay reviewable.
- A background review server records `output/review-server.pid` and logs to `output/review-server.log`.
  So it runs beside a background dev server.
- All dataset content is invented, with `example.com` emails.
  Its times shift by the whole days since its `export-time`, so recent data stays recent.
- [review-instance.spec.js](../webapp/tests/e2e/review-instance.spec.js) checks a running instance when `HISCORES_REVIEW_URL` names it.
  `HISCORES_REVIEW_SCREENSHOTS` names a directory for screenshots of each view at 390 and 1280 px.

```bash
HISCORES_REVIEW_URL=http://localhost:8090 npx playwright test tests/e2e/review-instance.spec.js --project desktop-light
```

The server serves `GET /__review/session` and marks its `index.html` only with `--review-session-token`, which `review start` sets.
Production refuses that option with exit code `2`, so neither the dataset nor the review sign-in reaches it.

### Layout
- `server/`: Java 25 Gradle module; `gradle.properties` holds the version for all manifests.
- `webapp/`: vanilla ES module SPA generated from support.webapp v0.6.0 with the `bright` look; `src/` is the web root and `src/vendor/design/` the vendored design system.
- `admin/`: Admin Console web root, served at `/admin`, with its own `package.json`, tests, and `design.json`.
  It vendors the `neutral` look of support.webapp v0.6.0 into `vendor/design/` and imports the sign-in and API modules of the web app from `/js/`, so it needs the web app at the site root.
  Its page loads admin files from `/admin/` and shared icons from `/`, so `/admin` works without a trailing slash.
  `npm run serve` in `admin/` serves both apps like the server does, at `http://127.0.0.1:4174/admin/`.
- `server/Dockerfile`: the Cloud Run image, built from the `dockerBuildContext` Gradle task.
- `scripts/`: Python devops and bootstrap scripts with their tests in `scripts/tests/`; `cloud_run.py` holds the Cloud Run commands.
  `review_data.py` loads the invented `review-dataset.json` of the review instance.

### App Icons
The icons come from the support.webapp [app icons spec](https://github.com/gpellicciotta/support.webapp/blob/main/docs/specs/app-icons.md) at tag v0.6.0; never edit them here.
- `blue-flat`: [favicon.ico](../webapp/src/favicon.ico), [hiscores-icon.svg](../webapp/src/img/hiscores-icon.svg), and [hiscores-icon-256.png](../webapp/src/img/hiscores-icon-256.png) (registered as the Auth relying-party logo).
- `blue-dimensional`: [install/](../webapp/src/img/install/) holds the Apple touch icon and the manifest `any` and `maskable` PNGs.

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
The SPA signs users in through [Auth](https://auth.pellicciotta.com) with the relying-party name `hiscores`:
1. **Start:** the Sign in button saves a random `state` and the current route in `sessionStorage` and sends the browser to `https://auth.pellicciotta.com/sign-in` with `app-name`, `app-redirect-url`, and `app-state`.
2. **Return:** Auth redirects to `{{app-origin}}/#/auth-callback?authorization-code={{code}}&state={{state}}`.
   The SPA removes the code from the address at once and refuses a `state` that differs from the saved one.
3. **Session:** `GET /api/auth-token/callback` trades the code for a one-time passcode, `POST /api/auth-token` trades that for a 30-day Bearer token, and `GET /api/users/me` loads the user.
4. **Storage:** the session lives in `localStorage` under `hiscores.session` until it expires, the user signs out, or the server answers `401`, which shows a session-expired banner.
5. **Sign out:** `DELETE /api/auth-token` revokes the token, then the SPA forgets it.

The Playwright tests in [auth.spec.js](../webapp/tests/e2e/auth.spec.js) replace Auth and the server routes with mocks.

---

## Admin Console Sign-In
The Admin Console signs in through the same [Auth](https://auth.pellicciotta.com) flow as the web app, with the relying-party name `hiscores`.
Both apps share the origin, so they share the session in `localStorage` under `hiscores.session`: signing in to one signs in to the other.
The Admin Console sends `Client-Version: hiscores.admin/{{version}}`.

1. **Start:** Sign in sends the browser to Auth with `app-redirect-url` set to the Admin Console address plus `#/auth-callback`, and the current route is saved to come back to.
2. **Return:** the console takes the code out of the address, checks `state`, and finishes as the web app does.
3. **Check:** a user whose `realms` lack `admin` sees an access-denied notice with a link back to `/`; a signed-out visitor sees a Sign in prompt.
4. **Sign out:** `DELETE /api/auth-token` revokes the token and the console forgets it. A `401` from any call ends the session the same way.

The relying-party registration of `hiscores` on Auth covers the `/admin/` return address, since Auth compares only the origin.
That cannot be tested here, because the Playwright tests in [console.spec.js](../admin/tests/e2e/console.spec.js) replace Auth with a mock.

---

## Production Environments
- **Compute:** the Cloud Run service `hiscores` in `europe-west1` of the project `pellicciotta-apps` runs the Java 25 server, which serves `webapp/` and `admin/`, at `https://hiscores.pellicciotta.com`.
- **Database:** the database `hiscores` on the shared Cloud SQL instance `db-1`, with `utf8mb4` and `utf8mb4_bin` (`R13`).
- **Identity:** the relying-party registration `hiscores` on [Auth](https://auth.pellicciotta.com), whose secret lives in Secret Manager.
- **Image:** Cloud Build builds `europe-west1-docker.pkg.dev/pellicciotta-apps/apps/hiscores:{{version}}` from [server/Dockerfile](../server/Dockerfile) on `eclipse-temurin:25-jre`.
- **Schema:** the Cloud Run job `hiscores-upgrade` runs the `upgrade-repository` action of the same image before each new revision serves traffic.

### Configuration in Production
- The service and the job share these settings, set by [cloud_run.py](../scripts/cloud_run.py) on every deploy:

| Variable                   | Value                                                                                                               | Source          |
| :------------------------- | :------------------------------------------------------------------------------------------------------------------ | :-------------- |
| `HISCORES_ENVIRONMENT`     | `production`                                                                                                        | Plain variable. |
| `HISCORES_BASE_URL`        | `https://hiscores.pellicciotta.com/api`                                                                             | Plain variable. |
| `HISCORES_AUTH_BASE_URL`   | `https://auth.pellicciotta.com`                                                                                     | Plain variable. |
| `HISCORES_AUTH_APP_NAME`   | `hiscores`, the name that the web app sends to Auth.                                                                | Plain variable. |
| `HISCORES_DB_USER`         | `hiscores`                                                                                                          | Plain variable. |
| `HISCORES_DB_JDBC_URL`     | `jdbc:mariadb://localhost/hiscores?localSocket=/cloudsql/{{instance-connection-name}}&allowPublicKeyRetrieval=true` | Plain variable. |
| `HISCORES_DB_PASSWORD`     | Password of the database user.                                                                                      | Secret Manager. |
| `HISCORES_AUTH_APP_SECRET` | Secret of the relying party `hiscores` in Auth.                                                                     | Secret Manager. |

- Cloud Run mounts the Cloud SQL instance as the Unix socket `/cloudsql/pellicciotta-apps:europe-west1:db-1`.
  MariaDB Connector/J reaches a Unix socket through JNA, so the server declares `net.java.dev.jna:jna`, and its start script passes `--enable-native-access=ALL-UNNAMED`.
- `allowPublicKeyRetrieval=true` lets the driver sign in when the cache of `caching_sha2_password` is empty.
  Without it, every new connection fails with "RSA public key is not available client side" after the database restarts.
  The connection to Cloud SQL is encrypted, so the key cannot be replaced on the way.
- Secret bindings use the version `latest`, which a new revision resolves when it starts.
  After rotating a secret, deploy again or create a new revision, because running instances keep the old value.
- The service runs as `hiscores-api-service@pellicciotta-apps.iam.gserviceaccount.com` with `roles/cloudsql.client` and `roles/secretmanager.secretAccessor` on its two secrets only.
- **[Decided]** The service keeps `--min-instances=0`, which costs nothing when idle.
  The hourly recycle bin purge, the request throttle, and the in-memory log buffer live in the instance, so an idle service purges only after its next request wakes it.
  Raise `--min-instances` in [cloud_run.py](../scripts/cloud_run.py) when the 30-day purge must not wait for traffic.

### Preparing the GCP Project
Run once, as an operator signed in with `gcloud auth login` and owning `pellicciotta-apps`; every step can run again.

```bash
python scripts/devops.py gcp-setup --dry-run
python scripts/devops.py gcp-setup --credentials
```

- It enables the APIs and creates the `apps` Docker repository, the runtime service account, the database `hiscores`, the empty secrets, and their access grants.
- It creates the deployer service account `hiscores-deployer`, a Workload Identity pool `github` with a provider that accepts only the repository `gpellicciotta/hiscores`, and lets that repository impersonate the deployer without a key file.
- With `--credentials`, it creates the database user with `gcloud sql users create`, sets its password with `gcloud sql users set-password --prompt-for-password`, and stores the two secret values that you type at hidden prompts.
  Type the same database password at both prompts; no password ever appears on a command line.
- The dry run lists every `gcloud` command and runs none.
- Afterwards, register the relying party `hiscores` in Auth with the base URL and redirect URL `https://hiscores.pellicciotta.com` and the logo URL `https://hiscores.pellicciotta.com/img/hiscores-icon-256.png`, and map the domain `hiscores.pellicciotta.com` to the service.
  Auth compares only the origin of a return address, so one registration covers both the web app and `/admin/`.

---

## Pushing to Production
Release a version, then deploy its tag after explicit operator approval:

```bash
python scripts/devops.py release --yes
python scripts/devops.py deploy v{{version}} --dry-run
python scripts/devops.py deploy v{{version}}
```

`deploy` checks that the version has no `-pre`, that the tag `v{{version}}` is on `origin`, and that CI passed for its commit.
It asks you to type `deploy v{{version}}`, then works from a temporary worktree of the tag and stops at the first failing step:
1. `gradlew :server:dockerBuildContext` stages the Dockerfile and the installed distribution in `server/build/docker`.
2. Cloud Build builds and pushes the image, and the image also gets the tag `latest`.
3. The plain variables are written to `server/build/cloud-run-environment.yaml`, which both `gcloud` deploys read.
4. The job `hiscores-upgrade` is deployed with the new image and executed with `--wait`; a failed upgrade stops the deploy while the previous revision keeps serving.
5. The service is deployed, and all traffic goes to the new revision.
6. The check polls `GET /api/status` for up to a minute until it reports the deployed version, `running`, and `connected`.

When the check fails, the deploy pins the traffic to the previous revision again.
The schema upgrade stays applied, because `upgrade-repository` keeps existing data.
Roll back by hand with `gcloud run services update-traffic hiscores --to-revisions={{revision}}=100 --region=europe-west1`.

### Deploying from GitHub Actions
The workflow [deploy.yml](../.github/workflows/deploy.yml) runs the same `deploy` from the Actions tab (`workflow_dispatch` with the version) and skips the typed confirmation, because starting the run is the approval.
- It signs in to Google Cloud with Workload Identity Federation; it needs no key file.
- Set the repository variables `GCP_WORKLOAD_IDENTITY_PROVIDER` (`projects/{{project-number}}/locations/global/workloadIdentityPools/github/providers/github-hiscores`) and `GCP_DEPLOYER_SERVICE_ACCOUNT` (`hiscores-deployer@pellicciotta-apps.iam.gserviceaccount.com`).
- The job uses the GitHub environment `production`; add required reviewers to it to gate every deploy.
- The secret `PACKAGES_TOKEN` resolves the GitHub Packages dependencies, as in [ci.yml](../.github/workflows/ci.yml).

### Building the Image Locally
`gradlew :server:dockerBuildContext` stages `server/build/docker`; `docker build server/build/docker` builds it with a local Docker engine.
Run it with `-e HISCORES_DB_JDBC_URL=jdbc:mariadb://{{host}}:3306/hiscores`, because the Unix socket exists only on Cloud Run.
