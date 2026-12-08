# T0001 Validation Proof

Verbatim results, recorded on 2026-12-08 on Windows 10 with Java 25.0.4.1, Python 3.15.2, and Node.js 22.14.0.
Docker is not installed on this machine, so the `db` actions ran only against a fake command runner.

## Failing tests before implementation

### Java: tests compiled before production code existed
Command: `gradlew :server:test --console=plain`
Exit code: 1

```text
...\ServerEndToEndTest.java:80: error: cannot find symbol
      server = new HiscoresServer(config, () -> DatabaseStatus.DOWN);
                   ^
    symbol:   class HiscoresServer
    location: class ServerEndToEndTest
  29 errors

* Try:
> Check your code and dependencies to fix the compilation error(s)
BUILD FAILED in 19s
1 actionable task: 1 executed
```

### Java: MIME type test before the override existed
Command: `gradlew :server:test --console=plain | grep -E "FAILED|tests completed|BUILD"`
Exit code: 1

```text
ServerEndToEndTest > setsMimeTypesThatTheBaseHandlerDoesNotKnow() FAILED
19 tests completed, 1 failed
> Task :server:test FAILED
BUILD FAILED in 18s
```

### Web app: precache test caught the new `js/api.js` file
Command: `npx vitest run`
Exit code: 1

```text
+ [
+   "js/api.js",
+ ]

 ❯ tests/unit/precache.test.js:13:56
     13|     expect(files.filter(path => !precached.has(path))).toEqual([]);
       |                                                        ^

 Test Files  1 failed | 2 passed (3)
      Tests  1 failed | 5 passed (6)
```

### Playwright smoke test before every test mocked the status call
Command: `python scripts/devops.py check`
Exit code: 1

```text
- Expected  - 1
    + Received  + 4
    - Array []
    + Array [
    +   "404 http://127.0.0.1:56445/api/status",
    +   "Failed to load resource: the server responded with a status of 404 (Not Found)",
    + ]
  4 failed
    [desktop-light] › tests\e2e\smoke.spec.js:53:1 › installs the service worker with every precached file
  16 passed (17.8s)
**[ERROR]** Finished devops check in 35.0s with status: failed
```

## Passing tests after implementation

### Java unit and end-to-end tests
Command: `gradlew :server:cleanTest :server:test :server:slowTest --no-build-cache --console=plain | grep -E "PASSED|SKIPPED|FAILED|BUILD"`
Exit code: 0

```text
CliTest > dbConnectivityFailureExitsWithOneWithoutLeakingThePassword() PASSED
CliTest > helpListsEveryActionAndOption() PASSED
CliTest > unknownActionExitsWithTwo() PASSED
CliTest > versionPrintsNameVersionAndCopyright() PASSED
CliTest > invalidOptionExitsWithTwo() PASSED
CliTest > noActionShowsHelp() PASSED
ServerConfigTest > environmentOverridesDefaults() PASSED
ServerConfigTest > usesBuiltInDefaultsWhenNothingIsSet() PASSED
ServerConfigTest > describeRedactsThePassword() PASSED
ServerConfigTest > treatsEmptyEnvironmentVariableAsUnset() PASSED
ServerConfigTest > commandLineOverridesEnvironmentInBothOptionForms() PASSED
ServerConfigTest > rejectsInvalidValuesAndUnknownOptions() PASSED
ServerEndToEndTest > versionEndpointReturnsTheServerVersion() PASSED
ServerEndToEndTest > unknownApiPathsReturnJsonNotFoundInsteadOfTheSpa() PASSED
ServerEndToEndTest > statusEndpointReportsHealthUptimeAndDatabase() PASSED
ServerEndToEndTest > servesTheAdminAppUnderAdmin() PASSED
ServerEndToEndTest > servesTheWebAppAtTheRootWithSpaFallback() PASSED
ServerEndToEndTest > statusEndpointIsDegradedWhenTheDatabaseIsDown() PASSED
ServerEndToEndTest > setsMimeTypesThatTheBaseHandlerDoesNotKnow() PASSED
BUILD SUCCESSFUL in 3s
```

The slow `MariaDbIntegrationTest` skipped itself because `HISCORES_TEST_DB_JDBC_URL` is not set (Gradle XML: `tests="1" skipped="1" failures="0"`).

### Full check: Markdown, Ruff, Spotless, Checkstyle, ESLint, design check, Vitest, pytest, Playwright, Gradle build
Command: `python scripts/devops.py check`
Exit code: 0

```text
All 11 markdown files passed linting.
All checks passed!
8 files already formatted
BUILD SUCCESSFUL in 1s
8 actionable tasks: 8 up-to-date
> hiscores-webapp@0.1.0-pre lint
> eslint .
> hiscores-webapp@0.1.0-pre check:design
> node src/vendor/design/bin/check.mjs
integrity: PASS
conformance: PASS
> hiscores-webapp@0.1.0-pre test
> vitest run
 RUN  v5.1.2 {{worktree}} Test Files  3 passed (3)
      Tests  6 passed (6)
   Start at  08:46:10
   Duration  342ms (import 46%, tests 20%, transform 19%, worker 14%)
> hiscores-webapp@0.1.0-pre test:slow
> playwright test
Running 20 tests using 4 workers
  20 passed (13.4s)
BUILD SUCCESSFUL in 5s
17 actionable tasks: 7 executed, 10 up-to-date
exit=0
```

The Markdown lint run used a temporary read-only copy of the main checkout's `PLAN.md` in the worktree, because `README.md` links it and the worktree has no `PLAN.md` link; the copy was deleted afterwards.

### Runtime smoke test of the installed server, started in the background without the database
Command: `python scripts/devops.py server start --background --no-db --port 18080`
Exit code: 0

```text
GET /api/version  -> 200 application/json; charset=utf-8, Cache-control: no-store
{"version":"0.1.0-pre+15e7255"}
GET /api/status   -> {"status":"degraded","version":"0.1.0-pre+15e7255","uptime-seconds":1,"database":{"status":"down"}}
GET /             -> 200 text/html (index.html holds #server-status)
GET /js/api.js    -> 200 application/javascript
GET /nope.css     -> 404
GET /api/nope     -> 404
python scripts/devops.py server status --port 18080 -> Server status: {'status': 'degraded', ... 'database': {'status': 'down'}}
python scripts/devops.py server stop -> Stopping server PID 42716
GET /api/version after stop -> connection refused (curl http code 000)
```

The database reported `down` because no MariaDB ran; the `up` path (`JdbcDatabaseProbe`, `db start`) is unverified here.
