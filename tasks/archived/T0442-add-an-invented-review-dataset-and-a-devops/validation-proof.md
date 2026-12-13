## Walkthrough & Validation

### Review regression verification
The browser regression uses portable MariaDB because Docker is unavailable.

`npm test -- --run tests/unit/auth.test.js` in `webapp/`, exit code 1 before the client fix:
```text
 Test Files  1 failed (1)
      Tests  4 failed | 24 passed (28)
```

`npm test -- --run tests/unit/auth.test.js` in `webapp/`, exit code 0 after the client fix:
```text
 Test Files  1 passed (1)
      Tests  28 passed (28)
```

`$env:HISCORES_REVIEW_URL='http://localhost:8090'; npx playwright test tests/e2e/review-instance.spec.js --project desktop-light --reporter=line` in `webapp/`, exit code 0:
```text
[4/6] [desktop-light] › tests\e2e\review-instance.spec.js:101:5 › shows the dataset users and games in the Admin Console at 1280 px
[5/6] [desktop-light] › tests\e2e\review-instance.spec.js:113:1 › keeps a change across a reload
[6/6] [desktop-light] › tests\e2e\review-instance.spec.js:130:1 › signing out keeps this browser signed out and lets a fresh browser sign in
  6 passed (12.9s)
```

`.\gradlew.bat --console=plain :server:test --tests *WebAppHandlerTest`, exit code 0:
```text
WebAppHandlerTest > signingOutRevokesOnlyThatBrowsersSessionSoAnotherBrowserStillSignsIn() PASSED

BUILD SUCCESSFUL in 3s
4 actionable tasks: 2 executed, 2 up-to-date
```

`python scripts/devops.py check`, exit code 0:
```text
> Task :server:check
> Task :server:build
BUILD SUCCESSFUL in 15s
18 actionable tasks: 4 executed, 14 up-to-date
```
The general check skipped database-dependent Java integration tests without their configured database.

### Summary
- `scripts/review-dataset.json`: invented users, games, scores, recycle bin entries, notifications, and one sharing token.
  [generate-dataset.py](generate-dataset.py) produced it once; all emails use `example.com`.
- `scripts/review_data.py`: checks the dataset, shifts its times by whole days, builds the SQL, and loads `hiscores_review`.
- `devops.py review start|stop`: builds, reloads the dataset, and runs the server on port 8090 with its own PID file and log.
- Server: `--review-session-token` (refused in production, redacted, masked in logs), `GET /__review/session`, and the meta tag.
- Web app: `reviewSignIn` in `auth.js`, called from `main.js`, signs in once per `start-id`.

### Environment limits
- Docker is not installed on this machine, so `devops.py review start` could not run end to end.
- Instead, [review-harness.py](review-harness.py) ran the real `devops.start_review` with the real loader, `upgrade-repository`, and background launch.
  Only `LocalServices.db_start` and `mariadb_exec` were replaced: SQL went to the portable `mariadb.exe` client of a throwaway MariaDB 11.8.10 on port 33062.
  The archive `mariadb-11.8.10-winx64.zip` from archive.mariadb.org matched its published SHA-256 `05d04b46…8d17`.
- The `docker exec` command lines themselves are covered by unit tests only (`test_loading_recreates_the_review_database_…`).
- The dev server check ran the server with the `server start` environment keys against an empty `hiscores` database on the same throwaway MariaDB, as root.

### Red phase
Tests written first; all three suites failed before the implementation.

```text
$ python -m pytest scripts/tests/test_review_data.py scripts/tests/test_devops.py -q
E   ModuleNotFoundError: No module named 'review_data'
ERROR scripts\tests\test_review_data.py
ERROR scripts\tests\test_devops.py
2 errors in 2.80s
exit 1
$ npx vitest run tests/unit/auth.test.js (in webapp/)
     × does nothing without the review meta tag 9ms
     × signs the reviewer in with the review token and remembers the start 1ms
     × replaces a stored session that has another token 1ms
     × signs in only once per start, so a Sign out stays signed out 1ms
     × signs in again once the start changes 1ms
     × keeps a stored session that already holds the review token 1ms
     × does nothing when the review path answers 404 23ms
     × does nothing when the review path fails or answers no token 1ms
     × restores the previous token and forgets the start when the user cannot be loaded 1ms
 Test Files  1 failed (1)
      Tests  9 failed | 20 passed (29)
$ gradlew :server:test --tests *ServerConfigTest --tests *WebAppHandlerTest
...ServerConfigTest.java:130: error: cannot find symbol
...ServerConfigTest.java:132: error: cannot find symbol
...ServerConfigTest.java:134: error: cannot find symbol
...WebAppHandlerTest.java:58: error: cannot find symbol
```

### Review instance start (harness), exit code 0

```text
$ python review-harness.py {{worktree}} {{worktree}}/output/mariadb/mariadb-11.8.10-winx64/bin {{worktree}}/output/review-root.txt
[... 4 lines omitted ...]
Creating table `notifications`
Retiring other versions
Recording version 0.1.0
Adding deleting user column to table `scores`
Retiring other versions
Recording version 0.2.0
Repository created at version 0.2.0: jdbc:mariadb://127.0.0.1:33062/hiscores_review
WARNING: option --ssl-verify-server-cert is disabled, because of an insecure passwordless login.
INFO    Loaded review-dataset.json into hiscores_review.
INFO    Review instance: http://localhost:8090/ signs in review@example.com; open it before /admin.
INFO    Server started in the background on http://localhost:8090/: PID 18536, log {{worktree}}\output\review-server.log
exit 0
```

The session route answers, the page carries the meta tag, the token reaches neither the server log file nor `GET /api/logs`, and it signs in the review user:

```text
$ curl http://127.0.0.1:8090/api/status; /__review/session; grep meta; grep token in logs; /api/users/me; /api/games?owner-id=me
{"name":"Hiscores","version":"0.2.1-pre+d6c8ff5","build-time":"2026-12-12T12:21:59Z","description":"Top scores across games","environment":"development","base-url":"http://localhost:8090/api","status":"running","repository-status":"connected","repository-version":"0.2.0","uptime-millis":8106,"uptime
session 200
1
0
{"id":1,"name":"Review User","email":"review@example.com","realms":["owner","admin"],"timezone":"UTC","creation-time":"2026-10-03T12:00:00Z","last-activity-time":"2026-12-12T11:00:00Z","deletion-time":null,"auth-user-id":null}
['Board Night', 'Orbit Runner', 'Pinball Practice', 'Puzzle Marathon', 'Quick Draw', 'Tetromino Sprint']
$ GET /api/logs as the review user; count of the token
134 output/logs.json
0
```

### A restart restores the dataset

```text
$ POST /api/games {"name":"Restart probe"}
201
$ GET /api/games (names)
['Board Night', 'Kart Cup', 'Orbit Runner', 'Pinball Practice', 'Puzzle Marathon', 'Quick Draw', 'Restart probe', 'Space Miners', 'Tetromino Sprint', 'Word Ladder']
start-id b8fce0d3-1d0d-4433-9014-ddf4a6a79a47
$ python scripts/devops.py review stop
Stopping server PID 18536
exit 0
after stop: 000
$ review-harness.py (second start)
INFO    Loaded review-dataset.json into hiscores_review.
INFO    Review instance: http://localhost:8090/ signs in review@example.com; open it before /admin.
INFO    Server started in the background on http://localhost:8090/: PID 27112, log {{worktree}}\output\review-server.log
start-id 520b62d4-7393-4cd6-964d-cd4d9cb22766
['Board Night', 'Kart Cup', 'Orbit Runner', 'Pinball Practice', 'Puzzle Marathon', 'Quick Draw', 'Space Miners', 'Tetromino Sprint', 'Word Ladder']
```

### The dev server shows the empty signed-out home page
Server on port 8080 with the `server start` environment keys, an empty `hiscores` database, and no review option:

```text
Repository created at version 0.2.0: jdbc:mariadb://127.0.0.1:33062/hiscores
INFO    Server started in the background on http://localhost:8080/: PID 5804, log {{worktree}}\output\server.log
$ curl dev server
GET /__review/session -> 404
0
[]
$ node playwright capture of http://localhost:8080/ (console errors, page errors, and responses >= 400 collected)
390 status 200 session null problems []
1280 status 200 session null problems []
```

### Review instance browser checks, exit code 0
The spec fails on any console error, page error, failed request, or response of 400 or higher.
This run was against the restarted instance, while the dev server ran on port 8080 beside it.

```text
$ HISCORES_REVIEW_URL=http://localhost:8090 HISCORES_REVIEW_SCREENSHOTS={{companion}} npx playwright test tests/e2e/review-instance.spec.js --project desktop-light --reporter=line
Running 6 tests using 1 worker

[1/6] [desktop-light] › tests\e2e\review-instance.spec.js:84:5 › shows the dataset in every signed-in view at 390 px
[2/6] [desktop-light] › tests\e2e\review-instance.spec.js:101:5 › shows the dataset users and games in the Admin Console at 390 px
[3/6] [desktop-light] › tests\e2e\review-instance.spec.js:84:5 › shows the dataset in every signed-in view at 1280 px
[4/6] [desktop-light] › tests\e2e\review-instance.spec.js:101:5 › shows the dataset users and games in the Admin Console at 1280 px
[5/6] [desktop-light] › tests\e2e\review-instance.spec.js:113:1 › keeps a change across a reload
[6/6] [desktop-light] › tests\e2e\review-instance.spec.js:130:1 › stays signed out after Sign out until the next start
  6 passed (6.5s)
exit 0
dev server still up: 200
```

### Completion check: full `devops check`, exit code 0
Lint, web app and Admin Console unit tests, script tests, both browser suites, and the Gradle build with every JUnit test.
The 24 skipped browser tests are `review-instance.spec.js` in four projects, skipped without `HISCORES_REVIEW_URL`.
The `SEVERE` purge lines in the log come from tests that use an unreachable database; they predate this task.

```text
$ python scripts/devops.py check > output/check.log 2>&1
All 12 markdown files passed linting.
All checks passed!
12 files already formatted
BUILD SUCCESSFUL in 8s
 Test Files  17 passed (17)
      Tests  223 passed (223)
 Test Files  5 passed (5)
      Tests  38 passed (38)
============================= 108 passed in 2.06s =============================
  24 skipped
  620 passed (3.7m)
  64 passed (18.0s)
BUILD SUCCESSFUL in 21s
devops check exit 0
```

The new JUnit tests in that run, and the JUnit totals counted from the log (419 PASSED, 0 FAILED):

```text
ServerConfigTest > describeHidesTheReviewSessionToken() PASSED
ServerConfigTest > reviewSessionTokenDefaultsToNoneAndResolvesFromTheEnvironmentAndCommandLine() PASSED
ServerConfigTest > reviewSessionTokenIsRefusedInProduction() PASSED
ServerConfigTest > startRefusesTheReviewSessionTokenInProductionWithExitCode2() PASSED
WebAppHandlerTest > theStartIdChangesAtEveryStart() PASSED
WebAppHandlerTest > withTheOptionOtherFilesAndTheAdminConsoleAreServedUnchanged() PASSED
WebAppHandlerTest > withTheOptionTheReviewSessionPathAnswersTheTokenAndAStartId() PASSED
WebAppHandlerTest > withTheOptionTheWebAppIndexCarriesTheReviewMetaTag() PASSED
WebAppHandlerTest > withoutTheOptionTheIndexIsServedUnchanged() PASSED
WebAppHandlerTest > withoutTheOptionTheReviewSessionPathAnswers404() PASSED
```

### Screenshots
Before: the only local instance was the dev server, signed out and empty.

- [dev-server-signed-out-390.png](before-dev-server-signed-out-390.png), [dev-server-signed-out-1280.png](before-dev-server-signed-out-1280.png)

After: the review instance, signed in as Review User.

- Games: [390](after-review-games-390.png), [1280](after-review-games-1280.png)
- Leaderboard of Tetromino Sprint: [390](after-review-leaderboard-390.png), [1280](after-review-leaderboard-1280.png)
- Inbox: [390](after-review-inbox-390.png), [1280](after-review-inbox-1280.png)
- Recycle bin: [390](after-review-recycle-bin-390.png), [1280](after-review-recycle-bin-1280.png)
- Settings: [390](after-review-settings-390.png), [1280](after-review-settings-1280.png)
- Admin Console users: [390](after-review-admin-users-390.png), [1280](after-review-admin-users-1280.png)
- Admin Console games: [390](after-review-admin-games-390.png), [1280](after-review-admin-games-1280.png)
- Signed out on the review instance: [1280](after-review-signed-out-1280.png)

### Cleanup

```text
$ python scripts/devops.py server stop
Stopping server PID 5804
$ python scripts/devops.py review stop
Stopping server PID 27112
$ processes kill --yes 1808
**[ERROR]** Failed to kill PID 1808: ERROR: The process with PID 1808 could not be terminated.
            Reason: This process can only be terminated forcefully (with /F option).
**[ERROR]** Finished processes kill in 0.2s with status: failed
$ mariadb-admin -uroot -h127.0.0.1 -P33062 shutdown (password through MYSQL_PWD)
left: []
2026-12-12 13:24:50 0 [Note] Shutdown completed; log sequence number 462346; transaction id 485
```
