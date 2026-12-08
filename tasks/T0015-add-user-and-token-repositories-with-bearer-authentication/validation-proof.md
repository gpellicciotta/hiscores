# T0015 Validation Proof

## Failing tests before implementation

Command: `./gradlew :server:test --tests '*AuthenticatorTest' --tests '*SchemaScriptTest'`
Exit code: 1

```text
AuthenticatorTest.java:12: error: package com.pellicciotta.hiscores.server.TokenRepository does not exist
  import com.pellicciotta.hiscores.server.TokenRepository.Type;
AuthenticatorTest.java:13: error: package com.pellicciotta.hiscores.server.UserRepository does not exist
  import com.pellicciotta.hiscores.server.UserRepository.User;
TokenRepositoryIntegrationTest.java:11: error: package com.pellicciotta.hiscores.server.TokenRepository does not exist
UserRepositoryIntegrationTest.java:11: error: package com.pellicciotta.hiscores.server.UserRepository does not exist
  100 errors
BUILD FAILED in 2s
```

## Gradle check after implementation

Command: `./gradlew check` (Checkstyle, Spotless, unit tests, slow tests, javadoc)
Exit code: 0

```text
AuthenticatorTest > theAdminRealmMakesAnAdminCaller() PASSED
AuthenticatorTest > theAddScoreHeaderMakesATokenCaller() PASSED
AuthenticatorTest > theRouterAnswers401WithoutCallingTheRouteWhenCredentialsAreInvalid() PASSED
AuthenticatorTest > theRouterAuthenticatesEachRequestAndPassesTheCallerToTheRoute() PASSED
SchemaScriptTest > tokensHoldTheBearerSecretInAUniqueColumn() PASSED
[... 23 more AuthenticatorTest cases, all PASSED ...]
BUILD SUCCESSFUL in 44s
Totals counted in the log: 129 PASSED, 0 FAILED, 72 SKIPPED
```

The 72 skipped tests are the `slow` MariaDB tests, among them `UserRepositoryIntegrationTest`, `TokenRepositoryIntegrationTest`, and `MariaDbIntegrationTest`.
`HISCORES_TEST_DB_JDBC_URL` is not set and Docker is not installed, so they did not run against a database.
They compile and are checked by Checkstyle and Spotless; run `python scripts/devops.py db start` and `test --slow` to execute them.

## Markdown lint of the changed documents

Command: `lint-markdown check --offline docs/specs/data-model-spec.md docs/specs/rest-api-spec.md CHANGELOG.md`
Exit code: 0

```text
All 2 markdown files passed linting.
```

## Full `python scripts/devops.py check` in the worktree

Command: `python scripts/devops.py check` (after `python scripts/bootstrap-dev-environment.py`, exit 0)
Exit code: 1, from a defect outside this task

```text
Command: lint-markdown check --offline
README.md:41:4: MD014 [valid-relative-links] Relative link 'PLAN.md' does not resolve to an existing file on disk
**[WARN]**  Found 1 lint issue across 11 files.
**[ERROR]** Finished devops check in 0.9s with status: failed
```

`README.md` links to `PLAN.md`, an untracked link that exists only in the primary checkout, so every worktree fails this stage.
This task changes neither file. `check` stops at the first failure, so I ran its remaining stages one by one:

| Command                                      | Exit | Result                                          |
| :------------------------------------------- | :--- | :---------------------------------------------- |
| `python scripts/devops.py test`              | 0    | Gradle unit tests, 14 + 27 webapp/script tests  |
| `python -m ruff check scripts`               | 0    | All checks passed                               |
| `python -m ruff format --check scripts`      | 0    | 8 files already formatted                       |
| `npm run lint` in `webapp/` and `admin/`     | 0    | clean                                           |
| `npm run check:design` in `webapp/`          | 0    | clean                                           |
| `python scripts/devops.py test --slow`       | 0    | 44 and 18 browser tests passed; MariaDB skipped |
| `./gradlew check`                            | 0    | see above                                       |
