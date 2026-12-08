# Validation proof

## Failing run before implementation
`./gradlew :server:test --tests "*RecycleBinPurgerTest" --offline`: BUILD FAILED, 46 compile errors (`RecycleBinPurger.Accounts`, `Reminders`, `Reminder`, `AccountResult`, `runAccounts` missing).

## RecycleBinPurgerTest after implementation
tests="19" skipped="0" failures="0" errors="0"

## Full server suite
`./gradlew test --offline`: BUILD SUCCESSFUL, 395 tests, 0 skipped, 0 failures, 0 errors (summed from build/test-results).

## python scripts/devops.py check (exit 0)
```
3:All 11 markdown files passed linting.
6:All checks passed!
56: Test Files  6 passed (6)
57:      Tests  93 passed (93)
65: Test Files  5 passed (5)
66:      Tests  38 passed (38)
82:============================= 54 passed in 2.40s ==============================
236:  148 passed (1.1m)
304:  62 passed (24.0s)
```

## Not run
- UserAdminIntegrationTest additions (deleteExpired and the job against MariaDB) are tagged slow and need HISCORES_TEST_DB_JDBC_URL; no Docker or MariaDB is available here, so they were compiled and linted but not executed.
- Check needed a temporary copy of the git-ignored PLAN.md (README links to it) and npm install in webapp and admin; both are removed or untracked.
