## Walkthrough & Validation

### Summary
Moved the close button of Settings, Recycle bin, Help, Inbox, and Sharing tokens into the wireframe top bar.
It is a borderless `.icon-button.app__view-close` with the `close` glyph, right before the account button.
It follows the inbox bell, any `app__view-actions` menu, and the visitor Sign in button.
`view-header--closable` and its preview rules are gone; the view header shrinks from 44 to 35 px.
Accessible names, return targets, and the Escape captions are unchanged; the button has no `title`.
A preview rule lets the brand name truncate before any top-bar button moves or clips.
No application code changed.

### Before: Close Check Fails (Red Phase)
Command: `node {{scratch}}/verify-close.cjs --phase before --widths 390,1280 --themes light --wireframes docs/design/ui-wireframes.html --out {{companion}}`
Exit code: `1`

```text
settings/profile 390px light: before=[] size=null target=null headerTop=16 headerHeight=44 brandTruncated=false
recycle-bin/entries 390px light: before=[] size=null target=null headerTop=16 headerHeight=44 brandTruncated=false
help/all 390px light: before=[] size=null target=null headerTop=16 headerHeight=44 brandTruncated=false
inbox/unread 390px light: before=[] size=null target=null headerTop=16 headerHeight=72 brandTruncated=false
token-manager/list 390px light: before=[] size=null target=null headerTop=16 headerHeight=96 brandTruncated=false
settings/profile 1280px light: before=[] size=null target=null headerTop=16 headerHeight=44 brandTruncated=false
recycle-bin/entries 1280px light: before=[] size=null target=null headerTop=16 headerHeight=44 brandTruncated=false
help/all 1280px light: before=[] size=null target=null headerTop=16 headerHeight=44 brandTruncated=false
inbox/unread 1280px light: before=[] size=null target=null headerTop=16 headerHeight=72 brandTruncated=false
token-manager/list 1280px light: before=[] size=null target=null headerTop=16 headerHeight=72 brandTruncated=false
States checked: 60
Screenshots: 10
Failures: 120
  FAIL settings/profile 390px light: expected one close button in the top bar actions, got 0
  FAIL settings/profile 390px light: in-view close remains (buttons 1, view-header--closable 1)
  FAIL settings/changed 390px light: expected one close button in the top bar actions, got 0
  FAIL settings/changed 390px light: in-view close remains (buttons 1, view-header--closable 1)
  FAIL settings/saved 390px light: expected one close button in the top bar actions, got 0
[... 113 lines omitted ...]
  FAIL token-manager/empty 1280px light: expected one close button in the top bar actions, got 0
  FAIL token-manager/empty 1280px light: in-view close remains (buttons 1, view-header--closable 1)
Browser problems: 0
```

### After: All Utility and Primary States at 360, 390, and 1280 px, Light and Dark
Command: `node {{scratch}}/verify-close.cjs --phase after --widths 360,390,1280 --themes light,dark --wireframes docs/design/ui-wireframes.html --out {{companion}}`
Exit code: `0`

The script checks every state of the five utility screens and eight primary states.
It asserts the top-bar position, name, glyph, size, border, center line, no overflow or clipping, and no console errors.

```text
settings/profile 360px light: before=[icon-button] size=44,44 target=dashboard headerTop=16 headerHeight=35 brandTruncated=false
recycle-bin/entries 360px light: before=[icon-button, app__view-actions] size=44,44 target=dashboard headerTop=16 headerHeight=35 brandTruncated=false
help/all 360px light: before=[icon-button] size=44,44 target=dashboard headerTop=16 headerHeight=35 brandTruncated=false
inbox/unread 360px light: before=[icon-button] size=44,44 target=dashboard headerTop=16 headerHeight=63 brandTruncated=false
token-manager/list 360px light: before=[icon-button] size=44,44 target=leaderboard headerTop=16 headerHeight=87 brandTruncated=false
[... 20 lines omitted ...]
settings/profile 1280px dark: before=[icon-button] size=44,44 target=dashboard headerTop=16 headerHeight=35 brandTruncated=false
recycle-bin/entries 1280px dark: before=[icon-button, app__view-actions] size=44,44 target=dashboard headerTop=16 headerHeight=35 brandTruncated=false
help/all 1280px dark: before=[icon-button] size=44,44 target=dashboard headerTop=16 headerHeight=35 brandTruncated=false
inbox/unread 1280px dark: before=[icon-button] size=44,44 target=dashboard headerTop=16 headerHeight=63 brandTruncated=false
token-manager/list 1280px dark: before=[icon-button] size=44,44 target=leaderboard headerTop=16 headerHeight=63 brandTruncated=false
States checked: 228
Screenshots: 30
Failures: 0
Browser problems: 0
```

### Stress: Top Bar at 320 px
Command: `node {{scratch}}/verify-close.cjs --phase after --widths 320 --themes light --wireframes docs/design/ui-wireframes.html`
Exit code: `0`

```text
settings/profile 320px light: before=[icon-button] size=44,44 target=dashboard headerTop=16 headerHeight=35 brandTruncated=false
recycle-bin/entries 320px light: before=[icon-button, app__view-actions] size=44,44 target=dashboard headerTop=16 headerHeight=35 brandTruncated=true
help/all 320px light: before=[icon-button] size=44,44 target=dashboard headerTop=16 headerHeight=35 brandTruncated=false
inbox/unread 320px light: before=[icon-button] size=44,44 target=dashboard headerTop=16 headerHeight=63 brandTruncated=false
token-manager/list 320px light: before=[icon-button] size=44,44 target=leaderboard headerTop=16 headerHeight=87 brandTruncated=false
States checked: 38
Screenshots: 0
Failures: 0
Browser problems: 0
```

### Markdown Lint
Command: `{{project-root}}/.venv/Scripts/lint-markdown check --offline` (as `scripts/devops.py lint` runs it)
Exit code: `0`

```text
All 12 markdown files passed linting.
```

Command: `{{project-root}}/.venv/Scripts/lint-markdown check --offline docs/specs/visual-style-guide.md CHANGELOG.md`
Exit code: `0`

```text
All 1 markdown files passed linting.
```

The project lint configuration excludes `CHANGELOG.md`, so only the style guide is linted.

### Screenshots
- Settings: [before-settings-390-light.png](before-settings-390-light.png), [before-settings-1280-light.png](before-settings-1280-light.png), [after-settings-360-dark.png](after-settings-360-dark.png), [after-settings-360-light.png](after-settings-360-light.png), [after-settings-390-dark.png](after-settings-390-dark.png), [after-settings-390-light.png](after-settings-390-light.png), [after-settings-1280-dark.png](after-settings-1280-dark.png), [after-settings-1280-light.png](after-settings-1280-light.png)
- Recycle bin: [before-recycle-bin-390-light.png](before-recycle-bin-390-light.png), [before-recycle-bin-1280-light.png](before-recycle-bin-1280-light.png), [after-recycle-bin-360-dark.png](after-recycle-bin-360-dark.png), [after-recycle-bin-360-light.png](after-recycle-bin-360-light.png), [after-recycle-bin-390-dark.png](after-recycle-bin-390-dark.png), [after-recycle-bin-390-light.png](after-recycle-bin-390-light.png), [after-recycle-bin-1280-dark.png](after-recycle-bin-1280-dark.png), [after-recycle-bin-1280-light.png](after-recycle-bin-1280-light.png)
- Help: [before-help-390-light.png](before-help-390-light.png), [before-help-1280-light.png](before-help-1280-light.png), [after-help-360-dark.png](after-help-360-dark.png), [after-help-360-light.png](after-help-360-light.png), [after-help-390-dark.png](after-help-390-dark.png), [after-help-390-light.png](after-help-390-light.png), [after-help-1280-dark.png](after-help-1280-dark.png), [after-help-1280-light.png](after-help-1280-light.png)
- Inbox: [before-inbox-390-light.png](before-inbox-390-light.png), [before-inbox-1280-light.png](before-inbox-1280-light.png), [after-inbox-360-dark.png](after-inbox-360-dark.png), [after-inbox-360-light.png](after-inbox-360-light.png), [after-inbox-390-dark.png](after-inbox-390-dark.png), [after-inbox-390-light.png](after-inbox-390-light.png), [after-inbox-1280-dark.png](after-inbox-1280-dark.png), [after-inbox-1280-light.png](after-inbox-1280-light.png)
- Sharing tokens: [before-tokens-390-light.png](before-tokens-390-light.png), [before-tokens-1280-light.png](before-tokens-1280-light.png), [after-tokens-360-dark.png](after-tokens-360-dark.png), [after-tokens-360-light.png](after-tokens-360-light.png), [after-tokens-390-dark.png](after-tokens-390-dark.png), [after-tokens-390-light.png](after-tokens-390-light.png), [after-tokens-1280-dark.png](after-tokens-1280-dark.png), [after-tokens-1280-light.png](after-tokens-1280-light.png)

### Not Run Here
The full `python scripts/devops.py check` runs in the parent session after the merge.

### Full Project Check (After Merge Onto main)
Command: `python scripts/devops.py check`
Exit code: `0`

```text
All 24 markdown files passed linting.
All checks passed!
[... markdown, Python, and Java lint output omitted ...]
integrity: PASS
conformance: PASS
integrity: PASS
conformance: PASS
 Test Files  13 passed (13)
      Tests  185 passed (185)
 Test Files  5 passed (5)
      Tests  38 passed (38)
============================= 66 passed in 1.77s ==============================
  548 passed (2.9m)
  64 passed (23.4s)
[... per-test output omitted ...]
> Task :server:build
BUILD SUCCESSFUL in 23s
18 actionable tasks: 8 executed, 1 from cache, 9 up-to-date
```
