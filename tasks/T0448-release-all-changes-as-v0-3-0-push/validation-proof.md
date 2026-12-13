## Walkthrough & Validation

### Summary
- Release v0.3.0 is tagged, pushed, and published; CI passed on the tag.
- Tag `v0.3.0` points at `bd3ab491f9bdeae91e66816929cc04d16c249921` ("Released version 0.3.0.").
- `main` is at `626994f`, which opens `0.3.1-pre`; both are on `origin`.
- The production deploy was **not run**: production cannot reach its database since 2026-12-12 11:45 UTC.
- Serving revision before any deploy: `hiscores-00002-9jh` (v0.2.0, 100% traffic), unchanged.

### Prepare (main checkout)
Commits on `main`:

```text
626994f Started version 0.3.1-pre after the 0.3.0 release.
bd3ab49 Released version 0.3.0.
6abf61f Started version 0.3.0-pre for the web app redesign release.
cee2653 Ignored local Markdown notes and leftover agent worktrees.
```

`python scripts/devops.py versions 0.3.0-pre` (exit 0):

```text
Setting version file and CHANGELOG.md to 0.3.0-pre.
Set the version in webapp/package.json.
Set the version in admin/package.json.
Set the version in webapp/src/js/api.js.
Set the version in admin/js/main.js.
```

### Check
`python scripts/devops.py check` (exit 0; full log in `check.log`):

```text
All 13 markdown files passed linting.
All checks passed!
 Test Files  17 passed (17)
      Tests  243 passed (243)
 Test Files  5 passed (5)
      Tests  38 passed (38)
============================= 108 passed in 3.64s =============================
  672 passed (4.4m)
  64 passed (26.7s)
BUILD SUCCESSFUL in 59s
```

### Database Upgrade Compatibility
Answer: the v0.2.0 server works with the extra nullable column `scores.deleted-by-user-id`.
- v0.2.0 inserts scores with an explicit column list (`HiscoreRepository.java:755`) and uses no `SELECT *`.
- v0.2.0 checks the schema version only in `upgrade-repository`; the server start does not.
- Only rerunning v0.2.0's `upgrade-repository` would refuse the newer schema `0.2.0`.

### Release
`python scripts/devops.py release --dry-run` (exit 0) listed the expected steps.
`python scripts/devops.py release --yes` (exit 0; full log in `release.log`):

```text
git tag v0.3.0
git push origin main
   2b38833..bd3ab49  main -> main
git push origin v0.3.0
 * [new tag]         v0.3.0 -> v0.3.0
https://github.com/gpellicciotta/hiscores/releases/tag/v0.3.0
[main 626994f] Started version 0.3.1-pre after the 0.3.0 release.
   bd3ab49..626994f  main -> main
Released v0.3.0: https://github.com/gpellicciotta/hiscores/releases/tag/v0.3.0.
```

`gh release view v0.3.0` assets: `hiscores-server-0.3.0.jar`, `-sources.jar`, `-javadoc.jar`.

### CI
`gh run watch 49092322747 --exit-status` on the tag (exit 0):

```text
completed success | check:success
```

`gh run list --branch main --limit 2`:

```text
49092331033 626994f completed success
49092321363 bd3ab49 completed success
```

### Deploy Dry Run
`python scripts/devops.py deploy v0.3.0 --dry-run` (exit 0):

```text
Deploy version: v0.3.0
Environment: production
Dry run: True
[dry-run] 0. create a temporary worktree of v0.3.0 (bd3ab491f9bd) in {{temp-dir}}
[dry-run] 1. build the Docker context: gradlew.bat --console=plain :server:dockerBuildContext
[dry-run] 2. build and push the container image: gcloud builds submit ... hiscores:0.3.0
[dry-run] 3. tag the image as latest
[dry-run] 4. deploy the upgrade job: gcloud run jobs deploy hiscores-upgrade ... --args=upgrade-repository
[dry-run] 5. migrate the production database: gcloud run jobs execute hiscores-upgrade ... --wait
[dry-run] 6. record the active revision
[dry-run] 7. deploy the service: gcloud run deploy hiscores ...
[dry-run] 8. route traffic to the latest revision
[dry-run] 9. record the new revision
[dry-run] 10. verify the deployment
[dry-run] Nothing was deployed to production.
```

### Blocker: Production Database Unreachable
`gcloud run services describe hiscores --format="value(status.traffic)"`:

```text
{'latestRevision': True, 'percent': 100, 'revisionName': 'hiscores-00002-9jh'}
```

`GET https://hiscores.pellicciotta.com/api/status` (v0.2.0, before any deploy):

```json
{"name":"Hiscores","version":"0.2.0+ce932c7","build-time":"2026-12-09T06:51:52Z","description":"Top scores across games","environment":"production","base-url":"https://hiscores.pellicciotta.com/api","status":"running","repository-status":"not connected","repository-version":null,"uptime-millis":725,"uptime":"less than a second","min-client-versions":{}}
```

Three more requests 5 seconds later still reported `"repository-status":"not connected"`.
The status route probes the database live, so this is not a cold-start artifact.
Production logs show `500` answers on `/api/games` and this cause, 44 times since `2026-12-12T11:45:02Z`:

```text
2026-12-13T09:29:21.297238Z	Caused by: java.sql.SQLException: RSA public key is not available client side (option serverRsaPublicKeyFile not set)
```

Diagnosis:
- Cloud SQL instance `db-1` runs `MYSQL_8_4`, whose default `caching_sha2_password` needs a full authentication after the server's cache empties.
- The JDBC URL `jdbc:mariadb://localhost/hiscores?localSocket=/cloudsql/...` sets neither `allowPublicKeyRetrieval` nor `serverRsaPublicKeyFile`.
- So every new connection fails until a secure connection primes the cache again.

Why the deploy did not run:
- Step 5 runs `upgrade-repository` over the same JDBC URL, so it would fail the same way.
- `status_matches` in `scripts/cloud_run.py` also requires `repository-status` `connected`.
- Every fix is outside the authorized scope:
  - a JDBC URL change in `scripts/cloud_run.py`, a code change after the v0.3.0 tag;
  - a change of the database user's authentication plugin on Cloud SQL, another service;
  - priming the cache with a password sign-in, which reads a secret.

### Smoke Test
Not run, because v0.3.0 is not deployed.
Open check for the owner: sign in with a real account after the deploy.
