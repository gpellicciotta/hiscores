---
task: T0037
round: 1
verdict: rejected
blocking: 2
reviewer: "@gemini"
reviewed_at: 2026-12-11T14:57:53Z
reviewed_commit: "46c5d22"
base_commit: "3a02f42"
branch: task/T0037-add-the-todos-side-bar-three-dot-view
session: antigravity-20261211-885958
session_agent: antigravity
session_created_at: 2026-12-11T14:51:40Z
---
# Review Findings: Task T0037 (Round 1)

## Summary
The side bar toggle cycle, resize handle, owned games list, three-dot view menu slot, top bar close button with Escape handling, and visitor menu are well structured and pass the full `python scripts/devops.py check` suite (204 web app unit, 38 admin unit, 66 Python script, 572 web app e2e, and 64 admin e2e tests, plus all linters, design checks, and `:server:build`). However, two user-visible behavioral defects in `webapp/src/js/shell.js` require rework before approval: owned-game tooltips in the icon rail include the monogram prefix (e.g. `S Snake`), and for visitors on Help or Settings the top bar close button sits before `Sign in` instead of right before the account button.

## Defects
1. **[Blocking] Owned games show their monogram prefix in icon-rail tooltips (`webapp/src/js/shell.js:477-481`).**
   `gameItem` creates the owned-game `<a>` with `<span class="nav-item__mark" aria-hidden="true">` and `<span class="nav-item__label">`, but omits a `title` attribute. In the rail state, `attachAppNav` delegates tooltips to `attachLabelTooltips` (`webapp/src/vendor/design/js/tooltip.js:153-163`), whose `labelOf()` checks `aria-label`, `aria-labelledby`, and `title` before falling back to joining all descendant text nodes without ignoring `aria-hidden="true"`. Hovering or focusing an owned game in the rail therefore shows `"S Snake"` / `"T Tetris Clone"` instead of `"Snake"` / `"Tetris Clone"`. Both the Todos baseline (`../todos.webapp/src/js/ui/layout.js:184,510`) and the approved wireframes (`docs/design/ui-wireframes.html:491-496`) set `title` on the sidebar links (`title: game.label` for owned games and `title: entry.label` for navigation links).

2. **[Blocking] Visitor top bar places the close button before `Sign in` instead of right before the account button (`webapp/src/js/shell.js:637`).**
   In `render()`, the signed-out branch calls `actions.replaceChildren(slot, closeButton, button('Sign in', ...), accountMenu(null))`. On visitor utility views (`#/help` and `#/settings`), this places the close button to the left of `Sign in` (`[X] [Sign in] [Visitor]`), contradicting both the style guide ("before the account button") and the approved T0043 wireframes on `main` (`docs/design/ui-wireframes.html:460-462`), which order visitor top-bar actions as `viewActions`, `Sign in`, `closeButton`, `accountMenu`. Neither `shell.spec.js` nor the captured Help screenshots covered the visitor close-button layout.

## Process Gaps
- **Parallel T0043 merge on `main` (`0975dee`):** T0043 landed on `main` after T0037 branched from `3a02f42`, updating the same `app__view-close` section of `docs/specs/visual-style-guide.md` and adding the `.app__brand` narrow-screen truncation guard in the wireframes. Reconciling with `main` (and adopting the `.app__brand` truncation CSS if desired) is recommended during rework so the merge is clean and matches the finalized style guide.
- **Undeclared file note:** `docs/specs/visual-style-guide.md` was modified without being listed under `### Declared Files` or noted under `Undeclared:` in the Execution Log.

## Required Rework
1. In `webapp/src/js/shell.js`, add `title: game.label` to `gameItem` (and `title: entry.label` to `navItem`) so icon-rail tooltips show the exact game name without the monogram prefix, and add an e2e test in `webapp/tests/e2e/shell.spec.js` verifying the rail tooltip text on an owned game.
2. In `webapp/src/js/shell.js`, order the signed-out top-bar actions as `(slot, signInButton, closeButton, accountMenu(null))` so the close button sits immediately before the visitor menu button, matching the approved wireframes, and add an e2e assertion in `webapp/tests/e2e/shell.spec.js` covering the visitor close button position and behavior on `#/help` or `#/settings`.
3. Re-run `python scripts/devops.py check` and update the affected validation screenshots/proof if needed.
