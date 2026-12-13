# Visual Style Guide
The design system of Hiscores and the app's local additions.

---

## Design System
- The app uses the shared [support.webapp](https://github.com/gpellicciotta/support.webapp) design system.
- Version: v0.6.0, pinned in [design.json](../../webapp/design.json).
- Look: `bright`, imported by [style.css](../../webapp/src/css/style.css) from the vendored copy.
- The shared style guide and gallery of support.webapp describe every shared token, component, and pattern.
- The app shell follows the shared skeletons; [index.html](../../webapp/src/index.html) keeps only the areas the app uses.
- The Admin Console in [admin/](../../admin/) uses the same release with the `neutral` look, pinned in [design.json](../../admin/design.json) and imported by [style.css](../../admin/css/style.css).
  It builds its shell with the shared admin console frame and adds no tokens or components of its own.

---

## Local Tokens
Defined in [tokens.css](../../webapp/src/css/tokens.css):
- `--app-section-gap`: the gap between the sections of the main area, a shared spacing step.
- `--app-menu-item-hover`: the hover and pressed ground of every `.menu` item, as clear as in Todos.
  Light is `#f1f5f9`, the Todos `gray-100`; dark is `#294350`, the bright `slate-800`.
  The look keeps its palette private, so the dark value is repeated as a raw value.
  The Admin Console defines no local tokens.

---

## Local Components
Defined in [app.css](../../webapp/src/css/app.css) and shown in the [gallery](../../webapp/src/demo/visual-style-gallery.html) or [ui-wireframes.html](../design/ui-wireframes.html):
- `side-panel__header`: the side panel title and its close button on one row.
  Use it at the top of every side panel; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#side-panel-header).

- `app-footer`: muted footer text in the action bar of pages with breadcrumb navigation.
  Use it only for the footer; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#app-footer).

- `row-meta`: muted, one-line secondary text under the main text of a list row.
  Use it inside `row__main`; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#row-meta).

- `token-link` and `token-meta`: a monospace sharing link wrapping at any character, and a wrapping dates line.
  Use both in `row__main`; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#token-link).

- `add-block`, `add-bar`, and `info-line`: bottom search-and-add bar in `.app__action-bar` on Dashboard and My games.
  Visitors see search only; disabled Add explains why below the field.
  A Retry control restores failed availability checks or creation attempts without clearing the name.
  See [the specimen](../../webapp/src/demo/visual-style-gallery.html#add-bar) and [ui-wireframes.html](../design/ui-wireframes.html#dashboard).

- `app__view-actions`: top-bar three-dot actions menu before the account button on Leaderboard and Recycle bin.
  Uses the `more-vertical` glyph of the local `img/icons.svg` sprite; see [ui-wireframes.html](../design/ui-wireframes.html#leaderboard).
  The leaderboard menu offers authorized game actions and score limits; eligible score rows offer deletion with Undo.

- `nav-item--sub`, `nav-item__mark`, and `panel-resize--sidebar`: owned games under My games, icon-rail monograms, and sidebar resize handle.
  Follows the Todos sidebar pattern; see [ui-wireframes.html](../design/ui-wireframes.html#dashboard).

- `app__view-close`: borderless top-bar `close` `.icon-button` on Settings, Recycle bin, Help, Inbox, and Sharing tokens.
  It sits right before the account button, after the bell and any `app__view-actions`, as in Todos T0440.
  It replaces `view-header--closable` and its in-view row; Escape, the return target, and accessible names stay.
  Its accessible name gives the tooltip, without a `title`; primary views show no close button.
  The brand name truncates before any top-bar button moves or clips; see [ui-wireframes.html](../design/ui-wireframes.html#recycle-bin).

- `score-form` and `token-form`: single-line wide layouts from `64rem` for Add score and Sharing tokens.
  See [ui-wireframes.html](../design/ui-wireframes.html#add-score-token) and [ui-wireframes.html](../design/ui-wireframes.html#token-manager).

- `bin`, `bin__find`, `bin__toolbar`, `bin__bulk`, and `bin-row`: Todos Recycle bin with find field, type filter, checkboxes, and bulk actions.
  Replaces `bin-main` and drops the Danger zone; see [ui-wireframes.html](../design/ui-wireframes.html#recycle-bin).

- `inbox-view` and `inbox-view__toolbar`: Todos Inbox with sticky selection toolbar, wide-screen cards, and Open-only rows.
  Drops the Danger zone; discarding all asks nothing; see [ui-wireframes.html](../design/ui-wireframes.html#inbox).

- `account-cards`: stacked cards of the Settings view with a `--space-5` gap.
  Account comes first, then Appearance, and the Danger zone last, in DOM order.
  Use it only for Settings; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#danger-zone).

- `danger-zone`: a danger-bordered card holding an explanation and right-aligned filled `button--danger` actions in `danger-zone__actions`.
  Kept only on Edit game, Sharing tokens, and Settings; dropped from Recycle bin and Inbox; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#danger-zone).

---

## Deviations
- None on shared tokens: the app overrides no shared token.
- Wide shell action bar: from `64rem`, `.app__action-bar` spans only the main column so the search-and-add bar stays beside the sidebar.
- Local glyphs: the local `img/icons.svg` sprite adds glyphs, so `support.webapp` stays unchanged.
  - `more-vertical`: the three-dot button of a view menu.
  - `admin`: the shield with a check mark of Auth, for Admin Console in the user menu and side bar.
  - `help`: the circled question mark of the neutral look that Todos uses, for Help in the user and visitor menus.
    It goes away once the bright look of `support.webapp` draws the circle.
  - `localGlyph` in `view-actions.js` builds them; Settings keeps the `settings` gear.
- Menu items: rules in `app.css` restyle the items of every `.menu` without changing shared tokens.
  - Hover and pressed grounds use `--app-menu-item-hover`, also on the item of the current route.
  - The ground stands out at least as much as in Todos: 1.10:1 in light, 1.40:1 in dark.
  - Link items drop the underline, so they match button items and still open in a new tab.
  - Danger items take `--color-danger-hover` on that ground, keeping text at 4.5:1 or more.
  - Rows and the side bar keep the hover ground of the look.
- The Settings view (`#/settings`, renamed from Account) follows Todos and Auth with these differences:
  - Account sits first, then Appearance, and the Danger zone last; the 2026-12-13 review reversed the earlier order.
  - The top-bar close button or Escape closes it.
  - Visitors can open Settings and Help, and see Games in the sidebar.
  - Sign out sits only in the Account card, not in the user menu.
  - Time zone is a browser-known select; Name and Email are read-only; Save profile stays disabled until changed.
  - Danger zone uses a filled `Delete account` button, inline confirmation, and a 30-day recovery notice with Undo deletion.

---

## App Icons
- Both apps use the shared Hiscores hexagon icons from the support.webapp [app icons spec](https://github.com/gpellicciotta/support.webapp/blob/main/docs/specs/app-icons.md) at v0.6.0.
- Favicons and in-app logos use `blue-flat`: [favicon.ico](../../webapp/src/favicon.ico), [hiscores-icon.svg](../../webapp/src/img/hiscores-icon.svg), and [hiscores-icon-256.png](../../webapp/src/img/hiscores-icon-256.png).
- The web app places the 32 px logo before its brand name using the shared `app__brand-logo` shell class.
- Install icons under [install/](../../webapp/src/img/install/) use `blue-dimensional` PNGs for Apple touch and the 192/512 px manifest entries.
- The Admin Console links the shared root icon URLs and adds no icon copies of its own.
