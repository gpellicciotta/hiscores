## Walkthrough & Validation

Command: `.venv/Scripts/python scripts/devops.py check` (run from the task worktree). Exit code: 0.

```text
All 11 markdown files passed linting.
All checks passed!
BUILD SUCCESSFUL in 1s
integrity: PASS
conformance: PASS
integrity: PASS
conformance: PASS
 Test Files  5 passed (5)
      Tests  69 passed (69)
 Test Files  3 passed (3)
      Tests  14 passed (14)
============================= 27 passed in 3.26s ==============================
  44 passed (26.8s)
  18 passed (10.3s)
AdminAppServingTest > servesTheNeutralLookAndTheSharedWebAppModules() PASSED
AdminAppServingTest > servesTheAdminPageWithAndWithoutTheTrailingSlash() PASSED
AdminAppServingTest > answersAMissingAdminFileWithA404InsteadOfThePage() PASSED
AdminAppServingTest > servesEveryFileTheAdminPageLoadsAsTheRightType() PASSED
BUILD SUCCESSFUL in 16s
```

The first run of the new script and service-worker tests failed before their implementation (5 pytest failures; the offline /admin Playwright test failed with "Received promise resolved instead of rejected").
The api.js `clientName` option was implemented before its unit test; that test was added right after and passes.
