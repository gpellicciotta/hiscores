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

### Not done
- `release --yes`, tag push, `deploy v0.1.0 --dry-run`, `deploy v0.1.0 --yes`, and production smoke tests need explicit operator approval and a release cut from `main`.
