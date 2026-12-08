## Walkthrough & Validation

### Summary
- Added `ApiRouter`, `ApiException`, and `ApiRequest`; `ApiHandler` now registers `GET /api`, `GET /api/version`, and `GET /api/status` on the router.
- Error bodies are `{"status": "error", "code": ..., "message": ..., "details": ...}`; unknown paths answer 404, wrong methods answer 405 with `Allow`.
- Not run: the slow MariaDB tests, because no `HISCORES_TEST_DB_JDBC_URL` is set in this environment.
- Environment note: `README.md` links to `PLAN.md`, an untracked link absent from worktrees; lint ran with a temporary, git-ignored copy of it that was removed afterward.

### Step 3: new tests fail before implementation
Command: `./gradlew.bat --offline :server:test --tests '*Api*' --tests '*ServerEndToEnd*' --console=plain`
Exit code: 1

```text
  C:\...\ApiRouterTest.java:223: error: cannot find symbol
      ApiRouter router = new ApiRouter();
                             ^
    symbol:   class ApiRouter
    location: class ApiRouterTest
  C:\...\ApiRouterTest.java:233: error: cannot find symbol
      ApiException exception = new ApiException(400, "invalid-body", "Bad body");
      ^
    symbol:   class ApiException
    location: class ApiRouterTest
  35 errors
BUILD FAILED in 4s
```

### Step 4: new tests pass
Command: `./gradlew.bat --offline :server:test --tests '*Api*' --tests '*ServerEndToEnd*' --console=plain`
Exit code: 0

```text
BUILD SUCCESSFUL in 7s
testsuite name="com.pellicciotta.hiscores.server.ApiRequestTest" tests="10" skipped="0" failures="0"
testsuite name="com.pellicciotta.hiscores.server.ApiRouterTest" tests="13" skipped="0" failures="0"
testsuite name="com.pellicciotta.hiscores.server.ServerEndToEndTest" tests="9" skipped="0" failures="0"
```

### Step 5: full check
Command: `python scripts/devops.py check`
Exit code: 0

```text
All 11 markdown files passed linting.
All checks passed!
8 files already formatted
BUILD SUCCESSFUL in 1s
 Test Files  3 passed (3)
      Tests  6 passed (6)
============================= 25 passed in 2.15s ==============================
  20 passed (14.0s)
> Task :server:slowTest UP-TO-DATE
> Task :server:test UP-TO-DATE
> Task :server:check UP-TO-DATE
> Task :server:build
BUILD SUCCESSFUL in 1s
exit=0
```
