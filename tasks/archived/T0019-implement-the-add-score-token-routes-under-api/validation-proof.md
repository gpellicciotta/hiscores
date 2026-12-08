## Walkthrough & Validation

### Summary
- Added `AddScoreTokenRoutes` with the five routes and wired it in `HiscoresServer`.
- Added `TokenRepository.pageAddScore` and `ApiRequest.optionalJsonBody`, both undeclared files, which the routes need.
- Marked the five routes `served` in `docs/specs/rest-api-spec.md` and added a `CHANGELOG.md` entry.

### Failing tests before the implementation
Command: `./gradlew.bat :server:test --tests '*AddScoreTokenRoutesTest' --offline -q`; the build failed, as expected, because `AddScoreTokenRoutes` did not exist.

```
AddScoreTokenRoutesTest.java:25: error: package AddScoreTokenRoutes does not exist
  private final class FakeStore implements AddScoreTokenRoutes.Store {
AddScoreTokenRoutesTest.java:42: error: method does not override or implement a method from a supertype
    @Override
[... 4 more "method does not override" errors omitted ...]
```

### New and affected tests pass
Command: `./gradlew.bat :server:cleanTest :server:test --offline --console=plain`, exit code 0. Counts come from `server/build/test-results/test/*.xml`.

```
BUILD SUCCESSFUL in 1s
AddScoreTokenRoutesTest        tests=24 skipped=0 failures=0 errors=0
ApiRequestTest                 tests=12 skipped=0 failures=0 errors=0
ServerEndToEndTest             tests=12 skipped=0 failures=0 errors=0
all server suites              tests=353 skipped=94 failures=0 errors=0
```

The 94 skipped tests are the MariaDB integration tests, which skip without a database.

### Fast suite
Command: `python scripts/devops.py test`, exit code 0.

```
============================= 27 passed in 2.08s ==============================
```

### Lint
Command: `python scripts/devops.py lint`, exit code 0, run with an empty untracked `PLAN.md` in the worktree and removed afterward.
The `PLAN.md` link of `README.md` otherwise fails `lint-markdown` in a worktree, where `PLAN.md` does not exist.
Spotless failed at first on three files whose line endings I had changed to CRLF; I restored LF and it passed.

```
> node src/vendor/design/bin/check.mjs
integrity: PASS
conformance: PASS
Command: "C:\Program Files\nodejs\npm.CMD" run check:design
> hiscores-admin@0.1.0-pre check:design
> node vendor/design/bin/check.mjs
integrity: PASS
conformance: PASS
```

### Slow suite
Command: `python scripts/devops.py test --slow`, exit code 0.

```
  18 passed (8.6s)
```

### Not verified
- `python scripts/devops.py db start` failed with `Docker is not installed or not on PATH`, so no MariaDB ran.
- `TokenRepositoryIntegrationTest.pageAddScoreReadsOneGameInPagesWithoutExpiredTokens` was written but skipped, so the SQL of `pageAddScore` has not run against a database.
- `python scripts/devops.py check` stops at the `README.md` lint failure in a worktree without `PLAN.md`, so I ran its `lint`, `test`, and `test --slow` steps one by one.
- The integration scenario, a score submission with a created token, waits for T0020.
