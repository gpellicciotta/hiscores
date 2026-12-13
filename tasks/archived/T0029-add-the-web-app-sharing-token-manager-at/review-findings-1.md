---
task: T0029
round: 1
verdict: rejected
blocking: 1
reviewer: "@gemini"
reviewed_at: 2026-12-08T21:54:15Z
reviewed_commit: "92c5cc5"
base_commit: "38f49b3"
branch: task/T0029-add-the-web-app-sharing-token-manager-at
session: antigravity-20261208-81ad00
session_agent: antigravity
session_created_at: 2026-12-08T21:48:31Z
---
# Review Findings: Task T0029 (Round 1)

## Summary
The sharing token manager implementation meets all functional goals, matches the REST API specification, and passes the full `devops.py check` suite in the local timezone (120 webapp unit tests, 38 admin unit tests, 63 script tests, 340 webapp Playwright tests, 64 admin Playwright tests, all linters, design checks, and Gradle build).
Rejected for one blocking defect: a unit test in `webapp/tests/unit/token-manager.test.js` mixes a UTC `now` constant with a local-time `datetime-local` input and fails deterministically in every timezone west of UTC.

## Defects
1. **[Blocking] Timezone-dependent unit test fails in all UTC-minus timezones (`webapp/tests/unit/token-manager.test.js`)**
   - Lines 15 and 28 define `now` in UTC (`Date.parse('2026-12-08T12:00:00Z')`) while passing `'2026-12-08T11:59'`, which `expiryRequest` parses in the machine's local timezone via `localTimeToIso`.
   - In any timezone west of UTC (UTC-1 through UTC-12), local `2026-12-08T11:59` converts to a UTC timestamp after `12:00:00Z`, so `expiryRequest` treats it as future and returns `{ body: { 'expiry-time': ... } }` instead of `{ error: ... }`.
   - Reproduced with `TZ=America/New_York npx vitest run tests/unit/token-manager.test.js`: `expiryRequest > rejects a time that has passed` fails with `{ body: { 'expiry-time': '2026-12-08T16:59:00.000Z' } }`.

## Process Gaps
- **New CSS classes undocumented in the visual style guide (`webapp/src/css/app.css`)**: `.token-link` and `.token-meta` were added to `app.css`, whose header notes that local additions should be listed in `docs/specs/visual-style-guide.md` and shown in `webapp/src/demo/visual-style-gallery.html`.
- **Edge-case timezone assertion in Playwright (`webapp/tests/e2e/token-manager.spec.js:9,104`)**: `TOKEN_238` uses `'expiry-time': '2099-12-31T12:00:00Z'` and asserts `'Expires Dec 31, 2099'`, which formats as `Jan 1, 2100` in UTC+12 to UTC+14 timezones; asserting against `describeToken` or `Intl.DateTimeFormat` avoids timezone coupling.

## Required Rework
1. Make `expiryRequest` unit tests in `webapp/tests/unit/token-manager.test.js` timezone-independent by computing `now` in local time (for example `const now = new Date('2026-12-08T12:00').getTime();` or `new Date(2026, 11, 8, 12, 0).getTime()`) so `'2026-12-08T11:59'` is always in the past regardless of `TZ`.
2. Re-run `npx vitest run tests/unit/token-manager.test.js` in both a negative-offset timezone (e.g., `TZ=America/New_York`) and default local timezone, plus `python scripts/devops.py check`.
