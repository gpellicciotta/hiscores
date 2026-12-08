# T0018 Validation Proof

## Walkthrough & Validation

### Red phase: new tests fail before the implementation
Command: `./gradlew :server:test --tests '*GameRoutesTest' --offline -q`; exit code 1.

```text
  C:\Dev-Projects\hiscores\.plan\work\T0018-...\server\src\test\java\com\pellicciotta\hiscores\server\GameRepositoryIntegrationTest.java:155: error: package GameRepository does not exist
      assertThrows(GameRepository.DuplicateGameNameException.class,
                                 ^
  C:\...\GameRepositoryIntegrationTest.java:202: error: package GameRepository does not exist
      assertThrows(GameRepository.StaleRevisionException.class, () -> repository.restore(game.id(), 1L));
                                 ^
  100 errors
BUILD FAILED in 11s
```

### Green phase: fast route tests
Command: `./gradlew :server:test --tests '*GameRoutesTest' --offline`; exit code 0.

```text
testsuite GameRoutesTest tests="33" skipped="0" failures="0" errors="0"
```

### Green phase: slow suite against a real MariaDB
No Docker is installed, so the run used a private temporary MariaDB 13.0.2 from the local installation on port 33018, with a fresh data directory (PID 27272, stopped with `processes kill 27272 --force --yes`).
Command: `./gradlew :server:slowTest --offline` with `HISCORES_TEST_DB_JDBC_URL` set to that server; exit code 0.

```text
GameRepositoryIntegrationTest             tests="13" skipped="0" failures="0" errors="0"
HiscoreRepositoryIntegrationTest          tests="30" skipped="0" failures="0" errors="0"
MariaDbIntegrationTest                    tests="2"  skipped="0" failures="0" errors="0"
NotificationRepositoryIntegrationTest     tests="13" skipped="0" failures="0" errors="0"
TokenRepositoryIntegrationTest            tests="17" skipped="0" failures="0" errors="0"
UserAdminIntegrationTest                  tests="8"  skipped="0" failures="0" errors="0"
UserRepositoryIntegrationTest             tests="10" skipped="0" failures="0" errors="0"
```

The first run had one failing test, `pageListsLiveGamesByNameFilteredByTextIgnoringCaseAndOwner`: my expectation ignored that `utf8mb4_bin` sorts capitals before lowercase letters. The test was wrong, not the code; I fixed the expectation.

### Completion check
Command: `python scripts/devops.py check`; exit code 0. Tail of the output:

```text
> Task :server:slowTest UP-TO-DATE
> Task :server:spotlessCheck UP-TO-DATE
> Task :server:test UP-TO-DATE
> Task :server:check UP-TO-DATE
> Task :server:build
BUILD SUCCESSFUL in 6s
18 actionable tasks: 2 executed, 16 up-to-date
```

Caveats:
- `slowTest` shows `UP-TO-DATE` in that run, so the Java slow suite did not run again inside it; its DB-backed run is the one above, made after the last change to `GameRepository` and `GameRoutes`.
  After it I changed only formatting (`spotlessApply`) and the expected route list of `ServerEndToEndTest`, a fast test that passed in the run of `python scripts/bootstrap-dev-environment.py` (233 Java tests).
- Two environment gaps surfaced and were fixed locally without touching the repository: `PLAN.md` is git-ignored and absent from the worktree, so the Markdown lint could not resolve the link in `README.md` (a temporary copy was used and removed); and `node_modules` was missing, so `python scripts/bootstrap-dev-environment.py` ran first.
