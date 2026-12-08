## Walkthrough & Validation

### Bootstrap in the task worktree
Command: `python scripts/bootstrap-dev-environment.py` — exit 0.

```
VersionsSqlTagCoverageTest > everySupportedVersionHasReleaseNotes() PASSED
> Task :server:check
> Task :server:build
BUILD SUCCESSFUL in 17s
Bootstrap complete. Next: python scripts/devops.py check
```

### Check (first run, before `PLAN.md` was visible in the worktree)
Command: `python scripts/devops.py check` — exit 1. `PLAN.md` is git-ignored and absent from a fresh worktree, so README's link failed.

```
README.md:41:4: MD014 [valid-relative-links] Relative link 'PLAN.md' does not resolve to an existing file on disk
**[WARN]**  Found 1 lint issue across 11 files.
**[ERROR]** Finished lint-markdown check in 0.1s with status: failed
```

### Check (second run, with an ignored read-only copy of `PLAN.md`)
Command: `python scripts/devops.py check` — exit 0 (no ERROR lines; `BUILD SUCCESSFUL in 1s` and `BUILD SUCCESSFUL in 5s`).

### Release dry-run
Command: `python scripts/devops.py release --dry-run` — failed on the branch precondition.

```
Release version: v0.1.0
Next version: v0.1.1-pre
Dry run: True
**[ERROR]** Releases must be cut from branch 'main' (currently on 'task/T0008-cut-the-v0-1-0-release-and-deploy').
**[ERROR]** Finished devops release in 0.1s with status: failed
```

### Outcome: released and deployed as v0.1.1
The tag `v0.1.0` was cut first (commit 87b9bf0) but never deployed: the release left `webapp/package.json`, `admin/package.json`, and the `CLIENT_VERSION` constants at `0.1.0-pre`, so CI failed on the tagged commit and `deploy` refuses a tag without green CI.
The pipeline was fixed (`sync_versions`, `release_assets` in `scripts/devops.py`), and the operator chose to release `v0.1.1` instead. The `v0.1.0` tag and GitHub release stay, undeployed.

| Step | Command | Result |
| :--- | :--- | :--- |
| Check on `main` | `python scripts/devops.py check` | exit 0 (56 script tests, 93 and 38 unit tests, 148 and 62 browser tests, Gradle build) |
| Release | `python scripts/devops.py release --yes` | tag `v0.1.1` on commit 735f6fc, GitHub release with the three 0.1.1 JARs, then `0.1.2-pre` opened |
| CI of the tag | GitHub Actions | success on 735f6fc (tag and `main`) |
| Preview | `python scripts/devops.py deploy v0.1.1 --dry-run` | 10 steps listed, nothing deployed |
| Deploy | `python scripts/devops.py deploy v0.1.1 --yes` | image `hiscores:0.1.1` built and tagged `latest`, job `hiscores-upgrade` ran, revision `hiscores-00001-wtz` serves 100% |
| Status check by `deploy` | `GET /api/status` | version `0.1.1`, `running`, `connected` |

The first deploy attempt failed at the upgrade job because `gcloud.cmd` on Windows read the `|` of the `^|^` environment delimiter as a pipe; `--set-env-vars` is now a plain comma list (commit ef4d74a).
The image of that attempt was built and pushed, and no service or job existed, so nothing needed rolling back.

Production smoke tests on `https://hiscores.pellicciotta.com` (domain mapped to the service with a CNAME to `ghs.googlehosted.com` in the zone `pellicciotta-dns-zone`):
- `/`, `/admin/`, `/img/app-icon.svg`, `/api/version`, `/api/status`: HTTP 200.
- `/api/users` without a token: 401. The sign-in callback answers 400 without a code and 403 with an invalid one.
- Auth's `GET /api/relying-party/redirect-check` for `app-name=hiscores` accepts both `https://hiscores.pellicciotta.com/#/auth-callback` and `https://hiscores.pellicciotta.com/admin/#/auth-callback`.
- The operator signed in through Auth in a browser and the sign-in worked.

### Known gaps found after the deploy
The web app lacks the Account, Game editor, Sharing token manager, Recycle bin, Help, Inbox, and user menu screens of the wireframes, and the Admin Console Users table misaligns the Name column; both are planned as T0027 to T0033 and are not part of this task.
