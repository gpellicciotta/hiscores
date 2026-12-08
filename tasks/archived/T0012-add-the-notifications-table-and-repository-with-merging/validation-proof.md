# T0012 Validation Proof

## Failing tests first
`python scripts/devops.py test` before the implementation, exit code 1:
```
NotificationRepositoryIntegrationTest.java:190: error: cannot find symbol
      repository.add(other, Type.INFO, Source.SCORE_REMOVED, "x", "x", null);
    symbol:   variable Source
  50 errors
BUILD FAILED in 3s
**[ERROR]** Finished devops test in 3.7s with status: failed
```

## After the implementation
`python scripts/devops.py test`, exit code 0 (Java unit tests, webapp 6 tests, scripts 25 tests):
```
NotificationMergeTest: tests="4" skipped="0" failures="0"
SchemaScriptTest: tests="8" skipped="0" failures="0"
Test Files  3 passed (3)
      Tests  6 passed (6)
============================= 25 passed in 2.84s ==============================
```

`python scripts/devops.py build`, exit code 0:
```
BUILD SUCCESSFUL in 1s
```

`python scripts/devops.py test --slow` (exit code 0): all 13 `NotificationRepositoryIntegrationTest` tests are SKIPPED, because no MariaDB is available here (no Docker, `HISCORES_TEST_DB_JDBC_URL` unset).
```
NotificationRepositoryIntegrationTest > discardDeletesOneNotification() SKIPPED
NotificationRepositoryIntegrationTest > addingBeyondTheCapDeletesTheOldestNotification() SKIPPED
[... 11 lines omitted ...]
BUILD SUCCESSFUL in 3s
```

`python scripts/devops.py check`, exit code 1, only from the Markdown linter:
```
README.md:41:4: MD014 [valid-relative-links] Relative link 'PLAN.md' does not resolve to an existing file on disk
**[ERROR]** Finished lint-markdown check in 0.2s with status: failed
```
The task worktree has no `PLAN.md` link; the main checkout has one. The change touches no Markdown link. Gradle checkstyle and spotless pass in `bootstrap-dev-environment.py`.
