## Walkthrough & Validation

### Summary
- Added `ScoreRoutes` (six routes), `Notifier`, `HiscoreRepository.findScore` and `scoresOfUser`, and the server wiring.
- Updated the REST API spec (scores are `served`, new `409 game-deleted`), the data model notes, and the changelog.
- `python scripts/devops.py check` stops at its first stage in a task worktree, so its stages ran one by one (see below).

### Step 3: new tests fail before the implementation
Command: `./gradlew --offline :server:compileTestJava -q` (exit code 1)

```text
ScoreRoutesTest.java:12: error: cannot find symbol
ScoreRoutesTest.java:30: error: package ScoreRoutes does not exist
ScoreRoutesTest.java:175: error: cannot find symbol
ScoreRoutesTest.java:91: error: cannot find symbol
ScoreRoutesTest.java:131: error: cannot find symbol
ScoreRoutesTest.java:159: error: cannot find symbol
HiscoreRepositoryIntegrationTest.java:540: error: cannot find symbol
HiscoreRepositoryIntegrationTest.java:541: error: cannot find symbol
[... 10 lines omitted ...]
```

### Step 4: new tests pass
Command: `./gradlew --offline :server:test --rerun --tests '*ScoreRoutesTest' --tests '*ServerEndToEndTest' --console=plain` (exit code 0)

```text
ScoreRoutesTest > aScoreThatDoesNotPlaceAnswersAcceptedAndStoresNothing() PASSED
ScoreRoutesTest > acceptsTheEdgesOfTheScoreRange() PASSED
ScoreRoutesTest > rejectsALimitOutsideOneToAThousand() PASSED
ScoreRoutesTest > deleteAnswersTheErrorsOfItsEntry() PASSED
ScoreRoutesTest > aTokenHolderSubmitsWithoutAnAccountAndNeedsAName() PASSED
ServerEndToEndTest > submitsListsDeletesAndRestoresAScoreThroughTheRunningServer() PASSED
[... 49 PASSED lines omitted: 42 ScoreRoutesTest + 13 ServerEndToEndTest in total, 0 FAILED ...]
BUILD SUCCESSFUL in 4s
```

### Step 5: completion check
Command: `python scripts/devops.py check` (exit code 1, before the first stage finished)

```text
Command: lint-markdown.EXE check --offline
README.md:41:4: MD014 [valid-relative-links] Relative link 'PLAN.md' does not resolve to an existing file on disk
**[WARN]**  Found 1 lint issue across 11 files.
**[ERROR]** Finished lint-markdown check in 0.1s with status: failed
**[ERROR]** Finished devops check in 0.4s with status: failed
```

`PLAN.md` is a Git-ignored link that exists in the primary checkout only, so this failure is environmental and unrelated to the change.
`README.md` is unchanged, and the Markdown files edited here raise no issue (11 files linted, 1 issue).
The stages then ran separately.

Command: `python -m ruff check scripts`, `python -m ruff format --check scripts`, `python -m pytest scripts/tests -q` (exit code 0)

```text
All checks passed!
8 files already formatted
27 passed in 1.94s
```

Command: `./gradlew --offline check --console=plain` (exit code 0), the full Java build with Spotless, Checkstyle, unit tests, and slow tests

```text
> Task :server:spotlessJavaCheck
> Task :server:test
> Task :server:checkstyleTest
> Task :server:checkstyleMain
> Task :server:check
BUILD SUCCESSFUL in 8s
```

Result of the Java run, summed from the JUnit XML reports: 399 tests, 97 skipped, 0 failures, 0 errors.

### Not run
- The 97 skipped tests are the MariaDB integration tests, which need `HISCORES_TEST_DB_JDBC_URL` with credentials this session does not have, and no Docker for `devops.py db start`.
  That includes the new `findScore` and `scoresOfUser` tests, so the SQL of those two methods is not executed anywhere yet.
- The web app and Admin Console suites (`npm run lint`, `check:design`, `test`, `test:slow`) did not run: the worktree has no `node_modules`, and `npm ci` fails because there is no `package-lock.json`.
  This change touches no JavaScript.
