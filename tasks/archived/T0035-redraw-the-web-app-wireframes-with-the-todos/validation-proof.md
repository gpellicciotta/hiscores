## Walkthrough & Validation

### Summary
Redrew the web app screens in `docs/design/ui-wireframes.html` with the Todos UI patterns and every decision in `docs/design/ui-review-2026-12-09.md`, updated `docs/specs/visual-style-guide.md`, `docs/requirements.md`, and `CHANGELOG.md`, and verified all wireframe states at phone and desktop widths in light and dark themes plus the full project check suite.

### Red-Phase Wireframe Check (Before Changes)
Command: `node "{{scratch}}/verify-wireframes.mjs" --phase before --only-checks --screenshots "{{companion}}"`
Exit code: `1`

```text
Captured BEFORE screenshots in C:\Dev-Projects\hiscores\.plan\tasks\T0035-redraw-the-web-app-wireframes-with-the-todos
Review decision failures: 44
  FAIL: Dashboard (phone): missing bottom .app__action-bar .add-bar
  FAIL: Dashboard (phone): old top search toolbar must be removed
  FAIL: Dashboard (phone): floating action button must be removed
[... 36 lines omitted ...]
  FAIL: Help: must include live topics Sharing links and Recycle bin (got ["All topics","App info","Welcome","FAQ","Release notes"])
  FAIL: Help: must include Report a problem action from live content
  FAIL: Inbox: missing close button
  FAIL: Inbox: missing sticky .inbox-view__toolbar
  FAIL: Inbox: sticky toolbar must show Mark read and Discard only (got [])
Overflow issues: 0
Browser/network problems: 0
```

### Green-Phase Wireframe Check (All Screens, States, Widths, Themes, and file://)
Command: `node "{{scratch}}/verify-wireframes.mjs" --phase after --screenshots "{{companion}}"`
Exit code: `0`

```text
Captured AFTER screenshots in C:\Dev-Projects\hiscores\.plan\tasks\T0035-redraw-the-web-app-wireframes-with-the-todos
Review decision failures: 0
Overflow issues: 0
Browser/network problems: 0
ALL WIREFRAME CHECKS PASSED.
```

### Full Project Verification
Command: `$env:PATH = "C:\Dev-Projects\hiscores\.venv\Scripts;$env:PATH"; $env:NO_PROXY = "127.0.0.1,localhost"; $env:no_proxy = "127.0.0.1,localhost"; python scripts/devops.py check`
Exit code: `0`

```text
All 12 markdown files passed linting.
All checks passed!
10 files already formatted
[... 21 lines omitted ...]
BUILD SUCCESSFUL in 8s
[... 13 lines omitted ...]
integrity: PASS
conformance: PASS
[... 4 lines omitted ...]
integrity: PASS
conformance: PASS
[... 18 lines omitted ...]
 Test Files  13 passed (13)
      Tests  185 passed (185)
[... 14 lines omitted ...]
 Test Files  5 passed (5)
      Tests  38 passed (38)
[... 15 lines omitted ...]
============================= 66 passed in 1.98s ==============================
[... 553 lines omitted ...]
  548 passed (2.4m)
[... 69 lines omitted ...]
  64 passed (17.4s)
[... 4676 lines omitted ...]
> Task :server:check
> Task :server:build
BUILD SUCCESSFUL in 23s
18 actionable tasks: 9 executed, 9 up-to-date
```

### Before and After Screenshots
- Dashboard: [before-dashboard-desktop-light.png](before-dashboard-desktop-light.png), [after-dashboard-desktop-light.png](after-dashboard-desktop-light.png), [after-dashboard-phone-dark.png](after-dashboard-phone-dark.png), [after-dashboard-rail-desktop-light.png](after-dashboard-rail-desktop-light.png)
- My games: [after-my-games-desktop-light.png](after-my-games-desktop-light.png), [after-my-games-phone-light.png](after-my-games-phone-light.png)
- Leaderboard: [before-leaderboard-desktop-light.png](before-leaderboard-desktop-light.png), [after-leaderboard-menu-desktop-light.png](after-leaderboard-menu-desktop-light.png), [after-leaderboard-owner-phone-light.png](after-leaderboard-owner-phone-light.png)
- Add score & Edit game: [after-add-score-desktop-light.png](after-add-score-desktop-light.png), [after-edit-game-desktop-light.png](after-edit-game-desktop-light.png)
- Sharing tokens: [before-tokens-desktop-light.png](before-tokens-desktop-light.png), [after-tokens-desktop-light.png](after-tokens-desktop-light.png)
- Settings & User menu: [before-settings-desktop-light.png](before-settings-desktop-light.png), [after-settings-desktop-light.png](after-settings-desktop-light.png), [after-settings-visitor-phone-dark.png](after-settings-visitor-phone-dark.png), [after-user-menu-visitor-desktop-light.png](after-user-menu-visitor-desktop-light.png)
- Recycle bin: [before-recycle-bin-desktop-light.png](before-recycle-bin-desktop-light.png), [after-recycle-bin-desktop-light.png](after-recycle-bin-desktop-light.png), [after-recycle-bin-phone-light.png](after-recycle-bin-phone-light.png)
- Help & Inbox: [after-help-desktop-light.png](after-help-desktop-light.png), [before-inbox-desktop-light.png](before-inbox-desktop-light.png), [after-inbox-desktop-light.png](after-inbox-desktop-light.png), [after-inbox-phone-dark.png](after-inbox-phone-dark.png)
