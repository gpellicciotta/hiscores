## Walkthrough & Validation

Added `AuthGateway`, `AuthTokenRoutes`, the `auth-client-java` 3.0.0 dependency, the `auth-*` settings, and the `Authenticator` wiring in `ApiHandler` and `HiscoresServer`.
Sign-in logic runs against an in-memory `AuthTokenRoutes.Store` and a fake `AuthGateway` in unit and end-to-end tests.
The database-backed `Store.of(...)` adapter is not exercised here: no Docker or MariaDB is available, so `slowTest` ran without a database and skipped its tests.

### Failing tests before implementation
Command: `./gradlew.bat --offline :server:compileTestJava -q`
Result: failed to compile, because `AuthGateway` and `AuthTokenRoutes` did not exist.

```text
AuthTokenRoutesTest.java:12: error: package com.pellicciotta.hiscores.server.AuthGateway does not exist
import com.pellicciotta.hiscores.server.AuthGateway.Identity;
AuthTokenRoutesTest.java:69: error: package AuthTokenRoutes does not exist
  static final class InMemoryStore implements AuthTokenRoutes.Store {
AuthTokenRoutesTest.java:181: error: cannot find symbol
  static final class FakeGateway implements AuthGateway {
  symbol:   class AuthGateway
ServerEndToEndTest.java:11: error: package com.pellicciotta.hiscores.server.AuthGateway does not exist
```

### Completion check
Command: `python scripts/devops.py check` (with a temporary empty `PLAN.md` in the worktree, deleted afterwards, because the README link check needs the untracked `PLAN.md` link)
Exit code: 0

```text
All 11 markdown files passed linting.
All checks passed!
 Test Files  5 passed (5)
      Tests  69 passed (69)
 Test Files  3 passed (3)
      Tests  14 passed (14)
============================= 27 passed in 2.28s ==============================
  44 passed (23.4s)
  18 passed (9.0s)
> Task :server:slowTest UP-TO-DATE
BUILD SUCCESSFUL in 8s
```

JUnit results: `AuthTokenRoutesTest` 21 tests, 0 failures; `ServerEndToEndTest` 12 tests, 0 failures.
