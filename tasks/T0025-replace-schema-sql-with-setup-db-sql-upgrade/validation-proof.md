# Validation Proof for T0025

## Failing tests first
Command: `./gradlew.bat --offline --console=plain :server:test` before `SchemaManager` and `Versions` existed. Exit code 1.

```text
> Task :server:compileTestJava FAILED
...\SchemaScriptTest.java:20: error: cannot find symbol
...\VersionsSqlTagCoverageTest.java:28: error: cannot find symbol
...\MariaDbIntegrationTest.java:38: error: cannot find symbol
...\ServerEndToEndTest.java:116: error: method does not override or implement a method from a supertype
[... 14 lines omitted ...]
```

## Unit suites and full Gradle build
Command: `./gradlew.bat --offline --console=plain build --rerun-tasks`. Exit code 0.

```text
> Task :server:compileJava
> Task :server:slowTest
> Task :server:spotlessJavaCheck
> Task :server:checkstyleMain
> Task :server:test
> Task :server:checkstyleTest
> Task :server:build
BUILD SUCCESSFUL in 24s
tests 382 skipped 0 failed 0   (build/test-results/test)
VersionsSqlTagCoverageTest ('10', '0', '0')   (tests, skipped, failures)
SchemaScriptTest ('9', '0', '0')
CliTest ('8', '0', '0')
```

## Slow suites against a real MariaDB 11.8.10
No Docker here, so the portable `mariadb-11.8.10-winx64.zip` from archive.mariadb.org ran as a throwaway server on port 33061.
SHA-256 `05d04b46763ea3dc9111bfc82dc061e0a158c682a73d31ba34b13f2653c88d17` matched `sha256sums.txt` of the archive.
Command: `./gradlew.bat --offline --console=plain :server:slowTest --rerun-tasks` with `HISCORES_TEST_DB_JDBC_URL`, `HISCORES_TEST_DB_USER`, `HISCORES_TEST_DB_PASSWORD`, and `HISCORES_TEST_DB_ALLOW_DROP=true` set.

```text
TokenRepositoryIntegrationTest > countActiveSessionsCountsOnlySessionsThatHaveNotExpired() FAILED
108 tests completed, 1 failed
com.pellicciotta.hiscores.server.MysqlUpgradeIntegrationTest.xml ('6', '0', '0', '0')
tests 108 skipped 0 failed 1
```

The single failure is not caused by this task: it fails the same way (`expected: <2> but was: <4>`) on the base commit 22ce0d9 in a clean checkout, because other tests of its class leave sessions. Follow-up: T0026.
Then the MariaDB, upgrade, and repository classes alone, exit code 0:

```text
MariaDbIntegrationTest > tokensHaveAUniqueSecretColumn() PASSED
MariaDbIntegrationTest > probeReportsTheActiveSchemaVersion() PASSED
MariaDbIntegrationTest > probeReportsUpAgainstTheLocalContainer() PASSED
MysqlUpgradeIntegrationTest > upgradeRefusesADatabaseNewerThanTheCodebase() PASSED
MysqlUpgradeIntegrationTest > setupCreatesEveryTableAtTheCodebaseVersion() PASSED
MysqlUpgradeIntegrationTest > upgradeOfACurrentDatabaseKeepsItsRows() PASSED
MysqlUpgradeIntegrationTest > upgradeOfAnEmptyDatabaseCreatesTheSchemaOfSetup() PASSED
MysqlUpgradeIntegrationTest > dropRemovesEveryTableAndLeavesNoActiveVersion() PASSED
MysqlUpgradeIntegrationTest > upgradeRefusesADatabaseWithTablesButNoVersion() PASSED
BUILD SUCCESSFUL in 10s
```

## upgrade-repository action on the installed distribution
Command: `server/build/install/hiscores/bin/hiscores.bat upgrade-repository` against the real database.

```text
Repository created at version 0.1.0: jdbc:mariadb://127.0.0.1:33061/hiscores
exit=0
error: The repository at jdbc:mariadb://127.0.0.1:33061/hiscores could not be upgraded: The repository is at version 1.0.0, newer than the supported version 0.1.0; run a newer server, or recreate a database made before the baseline 0.1.0
exit=1
```

## Not run: `python scripts/devops.py check` as one command
Command: `python scripts/devops.py check`. Exit code 1 at its first step.

```text
Command: ...\lint-markdown.EXE check --offline
README.md:41:4: MD014 [valid-relative-links] Relative link 'PLAN.md' does not resolve to an existing file on disk
**[WARN]**  Found 1 lint issue across 11 files.
**[ERROR]** Finished devops check in 0.5s with status: failed
```

The worktree has no root `PLAN.md` link, and that is the only lint issue. I ran the other steps one by one:
- `ruff check scripts` and `ruff format --check scripts`: passed.
- `pytest scripts/tests`: 27 passed.
- `gradlew build` (Spotless, Checkstyle, unit tests): passed.
- `npm run check:design` in `webapp` and `admin`: passed.
- `npm run lint` and `npm run test` in `webapp` and `admin`: not run. No `node_modules` and no lockfile exist, so `eslint` and `vitest` are missing. The only JavaScript change is the `repository-version` mock string in `admin/tests/e2e/support.js`.
