# Validation Proof

## Failing tests first

Command: `./gradlew.bat :server:test --tests '*RequestPoliciesTest' --tests '*ServerConfigTest'` — exit 1

```text
ServerConfigTest.java:83: error: cannot find symbol
  symbol:   method corsAllowedOrigins()
  location: variable config of type ServerConfig
31 errors
BUILD FAILED in 2s
```

## Full check

Command: `python scripts/devops.py check` (PLAN.md copied into the worktree temporarily so the README link resolves) — exit 0

```text
All 11 markdown files passed linting.
All checks passed!
BUILD SUCCESSFUL in 1s
 Test Files  5 passed (5)
      Tests  69 passed (69)
 Test Files  3 passed (3)
      Tests  14 passed (14)
============================= 27 passed in 2.05s ==============================
  44 passed (29.9s)
  18 passed (11.9s)
BUILD SUCCESSFUL in 12s
```

New tests: RequestPoliciesTest 18 passed, ServerConfigTest 9 passed (./gradlew :server:test, 0 failures).
