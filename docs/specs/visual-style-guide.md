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

---

## Deviations
- None: the app overrides no shared token.
