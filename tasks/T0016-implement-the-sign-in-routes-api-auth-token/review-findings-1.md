---
task: T0016
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T12:18:41Z
reviewed_commit: "d7889c2"
base_commit: "85f0374"
branch: task/T0016-implement-the-sign-in-routes-api-auth-token
session: claude-20261208-37417a
session_agent: claude-code
session_created_at: 2026-12-08T12:17:31Z
---
# Review Findings: Task T0016 (Round 1)

## Summary
The work meets the goals.

- **Dependency:** `auth-client-java` is pinned to 3.0.0, the version `todos.server/server/build.gradle` uses.
- **Callback:** `GET /api/auth-token/callback` validates the code with `RestBasedAuthService`, reads the `admin` realm from Auth `/api/users/me`, creates the user on the first sign-in, updates `name` and `email`, and adds `admin`. It never removes a realm. A duplicate email returns `403 sign-in-failed`, and a missing code returns `400 missing-authorization-code`.
- **POST:** `POST /api/auth-token` exchanges Basic email and passcode credentials for a session. The passcode is consumed once, and `TokenRepository` rejects expired ones. The passcode lasts 5 minutes and the session 30 days. The `remember-me` cookie is set, and a Bearer session is returned unchanged.
- **DELETE:** `DELETE /api/auth-token` revokes the session, clears the cookie, and returns `204`.
- **Shapes:** Request and response shapes follow `todos.server`: `email` and `one-time-passcode` for the callback, and `id`, `user-id`, `email`, `bearer-token`, and `expiration-time` for POST.
- **Wiring and settings:** `HiscoresServer` wires an `Authenticator` into the router. The three `auth-*` settings are documented, and the secret is masked in the listing.
- **Docs:** `CHANGELOG.md`, `docs/devops.md`, and the REST spec are updated.

Evidence:

- I ran `gradlew test --rerun-tasks`: BUILD SUCCESSFUL with 0 failures and 0 skips.
  - `AuthTokenRoutesTest`: 21 tests.
  - `ServerEndToEndTest`: 12 tests.
  - `ServerConfigTest`: 10 tests.
- `checkstyleMain` and `checkstyleTest` pass.
- `python scripts/devops.py check` stops at the markdown lint `README.md:41 MD014 Relative link 'PLAN.md' does not resolve`. The cause is the review worktree, not this change: `PLAN.md` is untracked there, and `README.md` is untouched by the diff.

## Defects
None.

## Process Gaps
- Non-blocking: `devops check` fails in a task worktree because the `README.md` link to `PLAN.md` cannot resolve there. Run it in the primary checkout, or let the markdown lint skip plan-store files.
- Non-blocking: the database-backed `AuthTokenRoutes.Store.of` adapter is covered by no test. The Execution Log says so, because the environment has no Docker or MariaDB. Cover it in the slow suite when a database is available.
- Non-blocking: the diff touches 14 files and about 1,250 lines, against the declared estimate of 6 files and 400 lines. The Execution Log records the extra files, and the scope is justified.

## Required Rework
None.
