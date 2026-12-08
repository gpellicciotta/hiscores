# T0007 validation proof

Environment: Windows 10, Python 3.15 venv with support-python v4.0.0, Java 25, Gradle 9.7. Docker is not installed here, and no `gcloud` command ran against GCP.

## 1. Tests fail before the implementation

```text
$ .venv/Scripts/python -m pytest scripts/tests/test_cloud_run.py scripts/tests/test_devops.py -q -n 0
(exit code 2)
    return _bootstrap._gcd_import(name[level:], package, level)
           ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
scripts\tests\test_cloud_run.py:1: in <module>
    import cloud_run
E   ModuleNotFoundError: No module named 'cloud_run'
=========================== short test summary info ===========================
ERROR scripts\tests\test_cloud_run.py
!!!!!!!!!!!!!!!!!!! Interrupted: 1 error during collection !!!!!!!!!!!!!!!!!!!!
1 error in 0.35s
```

## 2. Scripts tests, Ruff, and Markdown lint after the implementation

```text
$ .venv/Scripts/python -m pytest scripts/tests -q   (exit code 0)

......................................................                   [100%]
54 passed in 3.18s
$ .venv/Scripts/python -m ruff check scripts && ruff format --check scripts   (exit code 0)
All checks passed!
10 files already formatted
$ .venv/Scripts/lint-markdown check --offline   (exit code 1)
README.md:41:4: MD014 [valid-relative-links] Relative link 'PLAN.md' does not resolve to an existing file on disk
**[WARN]**  Found 1 lint issue across 11 files.
**[ERROR]** Finished lint-markdown check in 0.1s with status: failed
```

The one Markdown finding is `README.md:41`, a link to `PLAN.md`, which the plan store links only in the primary checkout; it predates this task.

## 3. Gradle build (checkstyle, Spotless, Java unit tests, and the `dockerBuildContext` staging)

```text
$ ./gradlew --console=plain :server:dockerBuildContext   (exit code 0)
BUILD SUCCESSFUL in 6s
server/build/docker:
app
Dockerfile

server/build/docker/app:
admin
bin
CHANGELOG.md
lib
webapp
$ ./gradlew --console=plain build   (exit code 0)
[... test lines omitted ...]
VersionsSqlTagCoverageTest > supportedVersionsAreStrictlyAscending() PASSED
> Task :server:check
> Task :server:build
BUILD SUCCESSFUL in 15s
```

## 4. The JNA and localSocket wiring loads on Java 25

```text
$ server/build/docker/app/bin/hiscores version   (exit code 0)
Hiscores v0.1.0-pre+7e6da0e - Copyright (c) Giovanni Pellicciotta
$ HISCORES_DB_JDBC_URL="jdbc:mariadb://localhost/hiscores?localSocket=/cloudsql/x:y:z" server/build/docker/app/bin/hiscores test-db-connectivity   (exit code 1)
error: Database connection failed for jdbc:mariadb://localhost/hiscores?localSocket=/cloudsql/x:y:z: Socket fail to connect to address=(localSocket=/cloudsql/x:y:z). Unix domain sockets are not supported on Windows
```

The driver accepts `localSocket`; this Windows host cannot open a Unix socket, so the connection through `/cloudsql` is unverified until the first Cloud Run deploy.

## 5. Dry runs

```text
$ .venv/Scripts/python scripts/devops.py gcp-setup --credentials --dry-run   (exit code 0; lines cut to 150 characters)
[dry-run] 1. enable the APIs: gcloud services enable run.googleapis.com sqladmin.googleapis.com secretmanager.googleapis.com artifactregistry.googleap
[dry-run] 2. create the Docker repository: gcloud artifacts repositories create apps --repository-format=docker --location=europe-west1 --project=pell
[dry-run] 3. create the runtime service account: gcloud iam service-accounts create hiscores-api-service "--display-name=Hiscores API service" --proje
[dry-run] 19. create the GitHub workload identity provider: gcloud iam workload-identity-pools providers create-oidc github-hiscores --workload-identi
[dry-run] 20. let the repository impersonate the deployer: gcloud iam service-accounts add-iam-policy-binding hiscores-deployer@pellicciotta-apps.iam.
[dry-run] 21. create the database user (prompts for its password): gcloud sql users create hiscores --instance=db-1 --host=% --prompt-for-password --p
[dry-run] 22. store a new version of HISCORES_DB_PASSWORD: gcloud secrets versions add HISCORES_DB_PASSWORD --data-file=- --project=pellicciotta-apps
$ .venv/Scripts/python scripts/devops.py deploy v0.2.0 --dry-run   (exit code 1: no tag v0.2.0 exists on origin yet)
Deploy version: v0.2.0
Environment: production
Dry run: True
**[ERROR]** Tag 'v0.2.0' is not on origin; release v0.2.0 before deploying it.
**[ERROR]** Finished devops deploy in 0.5s with status: failed
```
