## Walkthrough & Validation

Added the Leaderboard, score submission, My games, and My scores views, the main navigation, and dashboard links.
Screenshots after the change (the views are new, so there is no before): [leaderboard desktop](after-leaderboard-desktop-light.png), [leaderboard mobile](after-leaderboard-mobile-dark.png), [add score desktop](after-add-score-desktop-light.png), [add score mobile](after-add-score-mobile-dark.png), [my games desktop](after-my-games-desktop-light.png), [my games mobile](after-my-games-mobile-dark.png), [my scores desktop](after-my-scores-desktop-light.png), [my scores mobile](after-my-scores-mobile-dark.png).

### Failing tests before the implementation

Command: `npx vitest run tests/unit/format.test.js` in `webapp/` — exit code 1.

```text
 FAIL  tests/unit/format.test.js [ tests/unit/format.test.js ]
Error: Cannot find module '../../src/js/format.js' imported from webapp/tests/unit/format.test.js
```

Command: `npx playwright test tests/e2e/views.spec.js --project=desktop-light` — exit code 1; 1 of 26 passed (the visitor navigation check), 25 failed.

### Unit tests

Command: `npx vitest run` in `webapp/` — exit code 0.

```text
 RUN  v5.1.2 webapp

 Test Files  6 passed (6)
      Tests  89 passed (89)
   Duration  414ms
```

### Lint

Command: `npx eslint .` in `webapp/` — exit code 0, no output.

Command: `npm run check:design` in `webapp/` — exit code 0.

```text
integrity: PASS
conformance: PASS
```

### Browser tests

Command: `npx playwright test` in `webapp/` — exit code 0; four projects (desktop and mobile, light and dark), new `views.spec.js` plus the existing specs.

```text
  ✓  146 [mobile-dark] › tests\e2e\views.spec.js:319:5 › my scores › shows a notice without scores
  ✓  147 [mobile-dark] › tests\e2e\views.spec.js:330:5 › navigation › shows the main navigation to signed-in users only
  ✓  148 [mobile-dark] › tests\e2e\views.spec.js:336:5 › navigation › reaches My games and My scores from the navigation

  148 passed (40.8s)
```

### Project check

Command: `python scripts/devops.py check` — exit code 1 at the Markdown lint step, before any test step.
The one issue is `README.md:41:4: MD014`, a link to `PLAN.md`, which a task worktree does not hold.
It exists on `main` without this change; no file of this task is involved.

```text
README.md:41:4: MD014 [valid-relative-links] Relative link 'PLAN.md' does not resolve to an existing file on disk
**[WARN]**  Found 1 lint issue across 11 files.
**[ERROR]** Finished devops check in 0.4s with status: failed
```
