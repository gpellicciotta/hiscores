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
  The Admin Console defines no local tokens.

---

## Local Components
Defined in [app.css](../../webapp/src/css/app.css) and shown in the [gallery](../../webapp/src/demo/visual-style-gallery.html):
- `side-panel__header`: the side panel title and its close button on one row.
  Use it at the top of every side panel; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#side-panel-header).
- `app-footer`: muted footer text in the action bar of pages with breadcrumb navigation.
  Use it only for the footer; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#app-footer).
- `row-meta`: a muted, one-line secondary text under the main text of a list row, such as a game description.
  Use it inside `row__main`; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#row-meta).
- `token-link`: a block of monospace text that wraps at any character, for a long sharing link in a list row.
  `token-meta` lets a `row-meta` line wrap instead of truncating; use both in `row__main`; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#token-link).
- `bin-main`: the content of a Recycle bin row: a type chip (`bin-main__type`) beside the name (`bin-main__name`) and the dates (`bin-main__meta`), which start at the same position.
  Use it with `row__main`; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#bin-main).
- `inbox`: the Inbox list as cards of its own, each with a border and a `--space-4` gap between cards, followed by a `danger-zone` with a `--space-5` gap.
  Defined in app.css over the design system `inbox` pattern; use it only for the Inbox view.
- `account-cards`: the cards of the Account view in one column with a `--space-5` gap.
  Use it only for the Account view; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#danger-zone).
- `danger-zone`: a card with a danger border that holds an explanation and right-aligned destructive actions in `danger-zone__actions`.
  Use it as the last card of a view; see [the specimen](../../webapp/src/demo/visual-style-gallery.html#danger-zone).

---

## Deviations
- None: the app overrides no shared token.
- The Account view follows the Account views of Auth and todos.webapp, with these differences:
  - Sign out sits only in the Session card, not in the user menu.
  - The time zone is a select of the zones the browser knows, and name and email are read-only because Auth manages them.
  - The Danger zone marks the account for deletion with an inline confirmation and shows the recovery notice with Undo deletion; it is a bordered card like the others and not a ruled section.
  - The view needs a session, so a visitor sees a sign-in notice and the theme has no separate view.

---

## App Icons
- Both apps use the shared Hiscores hexagon icons from the support.webapp [app icons spec](https://github.com/gpellicciotta/support.webapp/blob/main/docs/specs/app-icons.md) at v0.6.0.
- Favicons and in-app logos use `blue-flat`: [favicon.ico](../../webapp/src/favicon.ico), [hiscores-icon.svg](../../webapp/src/img/hiscores-icon.svg), and [hiscores-icon-256.png](../../webapp/src/img/hiscores-icon-256.png).
- The web app places the 32 px logo before its brand name using the shared `app__brand-logo` shell class.
- Install icons under [install/](../../webapp/src/img/install/) use `blue-dimensional` PNGs for Apple touch and the 192/512 px manifest entries.
- The Admin Console links the shared root icon URLs and adds no icon copies of its own.
