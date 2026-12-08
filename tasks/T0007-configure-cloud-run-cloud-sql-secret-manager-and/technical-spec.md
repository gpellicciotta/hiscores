## Technical Specifications

### Scope
- Container: `server/Dockerfile` runs the `installDist` layout (jars, `webapp/`, `admin/`, `CHANGELOG.md`) on `eclipse-temurin:25-jre`.
- Cloud SQL: the server connects through the `/cloudsql/{{instance}}` Unix socket that Cloud Run mounts; MariaDB Connector/J needs JNA for it.
- Secret Manager: `HISCORES_DB_PASSWORD` and `HISCORES_AUTH_APP_SECRET` reach the service as secret-backed environment variables.
- Pipeline: `scripts/cloud_run.py` builds every `gcloud` command; `devops.py deploy` and `devops.py gcp-setup` run them.
- CI/CD: `.github/workflows/deploy.yml` runs `devops.py deploy` from a release tag after a manual dispatch.
- Out of scope: running the commands against the real GCP project; that needs operator credentials and approval.

### Declared Files
- server/Dockerfile
- server/build.gradle
- gradle/libs.versions.toml
- CHANGELOG.md
- scripts/cloud_run.py
- scripts/devops.py
- scripts/tests/test_cloud_run.py
- scripts/tests/test_devops.py
- .github/workflows/deploy.yml
- docs/devops.md

### Tests
- Unit: command builders, environment and secret bindings, deploy step order, setup plan, and the secret-free command lines.
- Integration: `devops.py deploy v{{version}} --dry-run` and `devops.py gcp-setup --dry-run` print the plan without running `gcloud`.

Completion check: `python scripts/devops.py check`
