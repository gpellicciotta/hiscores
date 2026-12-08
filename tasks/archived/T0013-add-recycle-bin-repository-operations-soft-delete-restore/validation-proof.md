## Walkthrough & Validation

The MariaDB-backed `HiscoreRepositoryIntegrationTest` cases did NOT run: no Docker and no test database credentials exist here. All 27 skipped.
The repository SQL is therefore unexecuted against a real MariaDB. Run `python scripts/devops.py db start`, then `python scripts/devops.py test --slow`.

### Failing tests before implementation
Command: `./gradlew :server:compileTestJava` (exit 1)

```text
HiscoreRepositoryIntegrationTest.java:333: error: cannot find symbol
HiscoreRepositoryIntegrationTest.java:345: error: cannot find symbol
HiscoreRepositoryIntegrationTest.java:346: error: cannot find symbol
[... 9 further "cannot find symbol" errors for softDeleteScore, restoreScore, RestoreResult, purgeExpired, RETENTION ...]
```

### Unit and slow suites after implementation
Command: `./gradlew :server:test :server:slowTest --rerun-tasks` (exit 0)

```text
RecycleBinPurgerTest > aFailedRunDoesNotStopLaterRuns() PASSED
:server:test > 44 tests completed
:server:slowTest > 31 tests completed, 31 skipped
BUILD SUCCESSFUL in 9s
```

### Lint, style, and build
Command: `./gradlew :server:check` after `:server:spotlessApply` (exit 0)

```text
BUILD SUCCESSFUL in 12s
```

### `python scripts/devops.py check` (exit 1, environmental)
It stops at lint-markdown on a file this task did not touch: the worktree has no `PLAN.md` link.

```text
README.md:41:4: MD014 [valid-relative-links] Relative link 'PLAN.md' does not resolve to an existing file on disk
**[ERROR]** Finished devops check in 1.8s with status: failed
```

`python scripts/devops.py test --slow` passes the Gradle slow suite, then fails on the webapp step:

```text
'playwright' is not recognized as an internal or external command,
**[ERROR]** Finished devops test in 14.7s with status: failed
```
