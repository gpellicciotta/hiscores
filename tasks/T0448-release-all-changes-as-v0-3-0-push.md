---
id: T0448
owner: "@claude"
session: claude-20261213-dd7e65
needs: ['T0444']
branch: task/T0448-release-all-changes-as-v0-3-0-push
worktree: .plan/work/T0448-release-all-changes-as-v0-3-0-push
status: active
started_at: "2026-12-13T09:08:42Z"
ended_at: —
review: none
preview: none
protocol: adhoc
usage:
  worker: {turns: 1, duration_s: 1377.6, input: 96, output: 18153, cache_read: 3287973, cache_write: 72038}
work_duration: 1394.6
---
# T0448: Release all changes as v0.3.0, push them, and deploy v0.3.0 to production

## Goals
Release everything on `main` as v0.3.0, including T0444, T0445, and T0446.
Push `main` and the tag `v0.3.0`, publish the GitHub release, and deploy v0.3.0 to production.
The owner fully authorized the push and the deploy on 2026-12-13.
The technical spec quotes that approval, sets its limits, and holds the steps and checks.

## Task Execution Steps
- [x] **[Read]**      Read the technical spec, above all its authorization and its limits.
- [x] **[Implement]** Commit the pending `.gitignore` change, complete the changelog, and start version 0.3.0-pre.
- [x] **[Verify]**    Run `devops.py check` and the release dry run on a clean `main`.
- [x] **[Implement]** Release v0.3.0 and push `main` and the tag.
- [x] **[Verify]**    Wait until CI passes on the tag, then run the deploy dry run.
- [ ] **[Implement]** Deploy v0.3.0 to production.
- [ ] **[Verify]**    Smoke-test production without changing data.
- [ ] **[Doc]**       Record the tag, the revision, and all output in `validation-proof.md`.

## Execution Log
- [2026-12-13] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-13] **[Doc]**
  Specified from the owner's 2026-12-13 request, which authorizes the push and the production deploy of v0.3.0.

- [2026-12-13] **[Implement]**
  Committed the .gitignore change and started version 0.3.0-pre on main with the completed changelog.
  - Commits cee2653 and 6abf61f.

- [2026-12-13] **[Verify]**
  devops.py check and release dry run passed on clean main; v0.2.0 server tolerates schema 0.2: explicit-column INSERT, no SELECT *, no startup version check.
  - Only rerunning v0.2.0 upgrade-repository would refuse the newer schema.

- [2026-12-13] **[Implement]**
  Released v0.3.0 at bd3ab49, pushed main and the tag, published the GitHub release; CI passed on the tag and main.
  - main now at 626994f opening 0.3.1-pre.

- [2026-12-13] **[Verify]**
  Deploy skipped: production v0.2.0 cannot reach MySQL 8.4 since 2026-12-12; caching_sha2_password needs allowPublicKeyRetrieval. Fix is outside authorized scope.
  - Serving revision unchanged: hiscores-00002-9jh.
  - Details in validation-proof.md.

- [2026-12-13] **[Decided]**
  On 2026-12-13 the owner approved fixing the production database URL, pushing it to main, and deploying v0.3.0 with its database upgrade.

- [2026-12-13] **[Implement]**
  Added allowPublicKeyRetrieval to the production database URL on main and pushed it; the deploy takes the URL from the main checkout, so v0.3.0 stays unchanged.

