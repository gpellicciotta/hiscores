## Technical Specifications

Scope: the web app views Leaderboard, score submission (sharing link and signed-in), My games, and My scores, plus the main navigation.
Out of scope: game editor, sharing token manager, score deletion, recycle bin, inbox, account, and help views.
Their wireframes need routes and API calls that other tasks own.

### Declared Files
- webapp/src/js/format.js
- webapp/src/js/main.js
- webapp/src/js/shell.js
- webapp/src/js/views/add-score.js
- webapp/src/js/views/common.js
- webapp/src/js/views/dashboard.js
- webapp/src/js/views/leaderboard.js
- webapp/src/js/views/my-games.js
- webapp/src/js/views/my-scores.js
- webapp/src/service-worker.js
- webapp/tests/unit/format.test.js
- webapp/tests/e2e/views.spec.js

### Tests
- Unit: `format.test.js` covers number and date text, score and name checks, UTC conversion, result and error wording, owner check, and grouping.
- Integration: `views.spec.js` drives each view in Chromium with a mocked API, in four viewport and theme projects.

Completion check: `npx vitest run && npx eslint . && npx playwright test` in `webapp/`
