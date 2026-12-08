## Walkthrough & Validation

### Failing tests before the implementation
Command: `./gradlew :server:test --offline -q` (exit code 1; the tests name classes that do not exist yet).
```text
RouteFixture.java:35: error: package UserRoutes does not exist
RouteFixture.java:35: error: package TokenAdminRoutes does not exist
RouteFixture.java:117: error: package Paging does not exist
RouteFixture.java:181: error: package Paging does not exist
RouteFixture.java:71: error: cannot find symbol
RouteFixture.java:111: error: method does not override or implement a method from a supertype
```

### Server unit tests after the implementation
Command: `./gradlew build --console=plain` (exit code 0; Checkstyle, Spotless, and all tests ran).
```text
UserRoutesTest > permanentDeleteRemovesTheAccountAndAnswersAResult() PASSED
UserRoutesTest > anAdminMarksAnotherAccountAndEndsAllItsSessions() PASSED
UserRoutesTest > updateWithATakenEmailAddressIsAConflict() PASSED
TokenAdminRoutesTest > currentMarksOnlyTheTokenOfTheRequest() PASSED
TokenAdminRoutesTest > noElementCarriesASecretOrAPasscode() PASSED
> Task :server:check
> Task :server:build
BUILD SUCCESSFUL in 14s
18 actionable tasks: 14 executed, 1 from cache, 3 up-to-date
```
Test report totals: 200 tests, 0 skipped, 0 failures, 0 errors; `UserRoutesTest` ran 31 and `TokenAdminRoutesTest` ran 15.

### Other suites of `python scripts/devops.py check`
Commands, each with exit code 0:
```text
python -m ruff check scripts            -> All checks passed!
python -m ruff format --check scripts   -> 8 files already formatted
python -m pytest -q scripts/tests       -> 27 passed in 2.04s
webapp: npm run lint, check:design, test -> integrity: PASS, conformance: PASS, 69 passed (69)
admin:  npm run lint, check:design, test -> integrity: PASS, conformance: PASS, 14 passed (14)
webapp: npm run test:slow               -> 44 passed (21.8s)
admin:  npm run test:slow               -> 18 passed (9.3s)
```

### Known gaps
Command: `python scripts/devops.py check` (exit code 1).
```text
Command: lint-markdown.EXE check --offline
README.md:41:4: MD014 [valid-relative-links] Relative link 'PLAN.md' does not resolve to an existing file on disk
**[WARN]**  Found 1 lint issue across 11 files.
**[ERROR]** Finished devops check in 0.8s with status: failed
```
- `README.md` links to `PLAN.md`, which is an untracked link that only the primary checkout has, so the Markdown lint fails in every task worktree. This task changed neither file. No other Markdown issue was found across the 11 files, so the edits to `CHANGELOG.md` and `rest-api-spec.md` lint clean. Because `check` stops at that first failure, its remaining stages were run one by one, as listed above.
- `UserAdminIntegrationTest` is tagged `slow` and skips without `HISCORES_TEST_DB_JDBC_URL`. This machine has no Docker and no provisioned test database, so the permanent-delete scenario (scores keep `player-name` and lose `player-id`) and the SQL of `UserRepository.page`, `TokenRepository.page`, `revokeListed`, and `revokeSessionsExcept` have not run against MariaDB here.
