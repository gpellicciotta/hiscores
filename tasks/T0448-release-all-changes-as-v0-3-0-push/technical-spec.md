## Technical Specifications

### Authorization
On 2026-12-13 the owner asked for this task in an interactive session, word for word:

> Then here make an adhoc-protocol task, depending on the others in Next Milestone, to release all changes as v0.3.0 and (hereby fully authorized) also push and deploy to production

This approves, for v0.3.0 of this repository only:
- the commits and the tag of the release, and pushing `main` and the tag `v0.3.0` to `origin`;
- the GitHub release with its JARs;
- `devops.py release --yes` and `devops.py deploy v0.3.0 --yes`, so the typed confirmations may be skipped.

It does not approve:
- `--skip-checks`, `--skip-ci-check`, a force push, or moving or deleting a tag;
- another version, such as v0.3.1 after a failure;
- reading or changing secrets, or `gcp-setup`;
- changes to other repositories or other services.

Suspend the task with the reason when a step needs any of these, or when a sign-in to GitHub or Google Cloud is missing.

### Where to Run
- `devops.py release` refuses to run outside the branch `main` and with uncommitted or untracked files.
- So run the release in the main checkout of the project, not in the worktree of this task.
- Check first that no other task is active and that T0444, T0445, and T0446 are on `main`.

### Prepare
1. The owner's change to `.gitignore` (`**/*.local.md`) is not committed. Keep it and commit it.
2. `.claude/worktrees/` in the main checkout holds a leftover agent worktree, which blocks the release as an untracked path.
   Ignore `.claude/worktrees/` in the same commit. Never delete the worktree.
3. Suspend the task when any other change is uncommitted; never stash, discard, or commit unknown work.
4. Read the changes since `v0.2.0` with `git log v0.2.0..main`, and correct the changelog where an entry is missing or wrong.
   It also lacks an entry for the implementor FAQ (`docs/implementor-faq.md`).
5. Set the version with `python scripts/devops.py versions 0.3.0-pre`.
   Check that `CHANGELOG.md`, the Gradle and package manifests, and both `CLIENT_VERSION` constants follow.
   The changelog heading must be `## v0.3.0-pre` with all entries of `## v0.2.1-pre` under it.
6. Commit as "Started version 0.3.0-pre for the web app redesign release."

### Database Upgrade
- The deploy runs `upgrade-repository` on the production database first.
- `upgrade-db.sql` gained schema version `0.2` after v0.2.0.
  It adds the nullable column `scores.deleted-by-user-id` with an index and a foreign key, so existing rows stay.
- The upgrade stays applied when the deploy rolls back. Check that the v0.2.0 server still works with the extra column, and log the answer before deploying.

### Release
```bash
python scripts/devops.py check
python scripts/devops.py release --dry-run
python scripts/devops.py release --yes
```

- The pipeline runs the checks, freezes the version, commits, tags, pushes `main` and the tag, creates the GitHub release, and opens `0.3.1-pre`.
- Wait for CI on the commit of the tag to pass; the deploy requires it.
- When CI fails on the tag, suspend the task. In the first release that led to v0.1.1, which needs a new decision of the owner.

### Deploy
```bash
python scripts/devops.py deploy v0.3.0 --dry-run
python scripts/devops.py deploy v0.3.0 --yes
```

- Note the serving revision before the deploy, for a rollback by hand.
- The deploy pins the traffic to the previous revision again when its status check fails. Then suspend the task with the output.

### Smoke Test
Check production with read-only requests and a browser; never change data there:
- `GET https://hiscores.pellicciotta.com/api/status` reports `0.3.0`, `production`, `running`, `connected`, and repository version `0.2.0`.
- `/`, `/#/help`, and `/admin/` load without console errors, and Help shows release 0.3.0.
- The titles say `Admin Console`, and the visitor menu shows the circled Help icon and a clear hover.
- `GET /__review/session` answers `404`, and the page has no `hiscores-review` mark, so the review sign-in is not in production.
- Sign-in with a real account needs the owner. List it as an open check in the proof, and never claim it.

### Declared Files
- `.gitignore`
- `gradle.properties`
- `webapp/package.json`
- `webapp/src/js/api.js`
- `admin/package.json`
- `admin/js/main.js`

### Tests
- Unit: none (a release of tested changes; `devops.py check` runs every unit test)
- Integration: the smoke test above, against production.

Completion check: GET https://hiscores.pellicciotta.com/api/status reports version 0.3.0
Size estimate: 6 files, 20 lines
