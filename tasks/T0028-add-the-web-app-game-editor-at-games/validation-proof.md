## Walkthrough & Validation

Added `game-editor.js` (routes `#/games/new` and `#/games/{{game-id}}/edit`), a New game button and Edit links on My games, and a shared `fieldMarkup` helper in `common.js`.
Screenshots after the change: [My games, phone](after-my-games-phone.png), [Game editor, phone](after-game-editor-phone.png), [My games, desktop](after-my-games-desktop.png), [Game editor, desktop](after-game-editor-desktop.png).
Screenshots before the change: [My games, phone](before-my-games-phone.png), [My games, desktop](before-my-games-desktop.png).
The editor has no before screenshot because its routes did not exist.

### Failing tests before the implementation
`npx vitest run tests/unit/game-editor.test.js` (exit 1)
```text
      3|
      4| const VALID = { name: 'Snake', description: '', 'score-count': '25' };

 Test Files  1 failed (1)
      Tests  no tests
```
`npx playwright test tests/e2e/game-editor.spec.js --reporter=dot --timeout=6000 --workers=6` (exit 1): every test of the spec failed on all four projects, for example:
```text
    [mobile-light] › tests\e2e\game-editor.spec.js:47:5 › new game › asks a visitor to sign in
    [mobile-light] › tests\e2e\game-editor.spec.js:128:5 › edit game › shows the game with its Danger zone
    [mobile-light] › tests\e2e\game-editor.spec.js:252:5 › my games buttons › shows a round floating New game button at the bottom right on a phone
```

### Passing after the implementation
`npx playwright test tests/e2e/game-editor.spec.js --project=desktop-light --reporter=line --workers=4` (exit 0)
```text
Running 18 tests using 4 workers
  18 passed (7.4s)
```
`npx playwright test --reporter=dot --workers=6` in `webapp/` (exit 0)
```text
Running 256 tests using 6 workers
  256 passed (1.2m)
```
`npx vitest run` in `webapp/` (exit 0)
```text
 Test Files  8 passed (8)
      Tests  111 passed (111)
```
`python scripts/devops.py check` (exit 0)
```text
> Task :server:check
> Task :server:build
BUILD SUCCESSFUL in 17s
18 actionable tasks: 8 executed, 1 from cache, 9 up-to-date
```
