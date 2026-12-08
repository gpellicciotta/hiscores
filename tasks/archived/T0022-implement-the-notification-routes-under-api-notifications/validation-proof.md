## Walkthrough & Validation

### Summary
- Added `NotificationRoutes` with `Store`, wired into `HiscoresServer`, serving the four routes under `/api/notifications`.
- Updated the expected route list in `ServerEndToEndTest` (undeclared file) because `/api` now lists four more routes.
- Marked the four routes `served` in `docs/specs/rest-api-spec.md` and added a `CHANGELOG.md` bullet.

### Failing tests first
Command: `./gradlew.bat :server:test --tests "*NotificationRoutesTest" --offline -q`
Exit code: 1

```text
NotificationRoutesTest.java:25: error: package NotificationRoutes does not exist
    static final class FakeNotificationStore implements NotificationRoutes.Store {
BUILD FAILED in 2s
```

### New tests pass
Command: `./gradlew.bat :server:test --tests "*NotificationRoutesTest" --offline -q`
Exit code: 0

```text
server/build/test-results/test/TEST-com.pellicciotta.hiscores.server.NotificationRoutesTest.xml:
tests="17" skipped="0" failures="0" errors="0"
```

### Full check
Command: `python scripts/devops.py check`
Exit code: 0
The worktree has no `PLAN.md` (a git-ignored link in the primary checkout), so the markdown linter rejected the `README.md` link.
I created an empty temporary `PLAN.md` in the worktree for the run and removed it afterwards.
I also ran `npm install` in `webapp/` and `admin/` because the worktree had no `node_modules`.

```text
All 11 markdown files passed linting.
All checks passed!
8 files already formatted
Spotless, Checkstyle, ESLint (webapp, admin), design checks: passed
Vitest: 69 passed (webapp), 14 passed (admin); pytest: 27 passed
Playwright: 44 passed (webapp), 18 passed (admin)
[... 1870 lines omitted: Gradle per-test lines ...]
> Task :server:check
> Task :server:build
BUILD SUCCESSFUL in 12s
```

Test totals in the final log: 0 failed, 101 skipped (the MariaDB integration tests, which skip when `HISCORES_TEST_DB_JDBC_URL` is not set), 17 `NotificationRoutesTest` passed.
