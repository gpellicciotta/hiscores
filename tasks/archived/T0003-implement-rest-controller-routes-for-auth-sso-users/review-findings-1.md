---
task: T0003
round: 1
verdict: approved
blocking: 0
reviewer: "@claude"
reviewed_at: 2026-12-08T11:11:14Z
reviewed_commit: "e3b06e8"
base_commit: "e49a665"
branch: task/T0003-implement-rest-controller-routes-for-auth-sso-users
session: claude-20261208-e45022
session_agent: claude-code
session_created_at: 2026-12-08T11:10:13Z
---
# Review Findings: Task T0003 (Round 1)

## Summary
The work meets every goal of T0003 and I approve it.
- `ApiRouter` matches a method and a `{{placeholder}}` pattern, prefers the route with more literal segments, rejects duplicate or malformed patterns, and takes realms and a description per route.
- `ApiException` plus `ApiRouter.writeError` send `{"status","code","message","details"}` as the spec Conventions require, with `details` as `null` when absent. An unexpected exception becomes `500 internal-error` with no cause in the message and is logged server-side.
- `ApiRequest` supplies strict query parsing, `jsonBody()` (`400 invalid-body` for empty, malformed, trailing-data, or non-object bodies), `identifier()` (`400 invalid-identifier` for non-digit, zero, or overflow values), and `intQueryParameter()` (`400 invalid-parameter`).
- `GET /api` returns `version` and `api-end-points` sorted by `uri-pattern` then method, matching the "Describe the API" entry. `GET /api/version` and `/api/status` now go through the router.
- An unknown path answers a JSON `404` and a wrong method a JSON `405` with an `Allow` header. `dispatch` returns `true` for every `/api` path, so the web app fallback never answers `/api`.
- Tests came first, and the Execution Log records the failing run (35 compile errors). There are 13 `ApiRouterTest`, 10 `ApiRequestTest`, and 9 `ServerEndToEndTest` cases, covering the 404, 405, and route-index behavior end to end.
- CHANGELOG.md and `rest-api-spec.md` are updated: `GET /api` is marked served, and the 404, 405, and 500 codes are added.

Verification I ran in the worktree:
- `gradlew :server:cleanTest :server:test build` passed. That includes checkstyle, spotless, and javadoc. The XML reports show 0 failures and 0 errors across 74 server tests.
- `devops test` passed: web app 6/6 and scripts 25/25.
- `devops lint` and `devops check` fail only on `README.md:41` (`PLAN.md` link does not resolve). See Process Gaps.

## Defects
None.

## Process Gaps
- Non-blocking: `devops check` and `devops lint` exit with status failed in this worktree. The markdown linter reports `README.md:41:4 MD014` because `PLAN.md` does not exist in the worktree. The plan store is git-ignored, and the diff does not touch README.md. This looks like an environment artifact of running in a worktree, not a defect of T0003. The Execution Log says the check passed, which I could not reproduce for the lint stage here. Every other stage (Gradle build, Java lint, web app, scripts) passes.
- Non-blocking: `HiscoresServer.java` is listed under Declared Files but is not in the diff. That is harmless because the router wiring lives in `ApiHandler`. The declared list could be trimmed.
- Non-blocking: the `rest-api-spec.md` Summary table still lists `GET /api/status` as `planned`, although the route is served. This predates T0003, but the task already edited that table for `GET /api`, so it could be fixed in passing.

## Required Rework
None.
