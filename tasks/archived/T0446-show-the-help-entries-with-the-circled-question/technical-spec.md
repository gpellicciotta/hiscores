## Technical Specifications
This is an owner request from the 2026-12-13 review: the Help icon must look as in Todos, with a circle around the question mark.

### Cause
- Both apps draw the shared core icon `icon-help` of support.webapp, but each look ships its own sprite.
- Todos uses the neutral look, whose glyph has the circle.
- The web app uses the bright look, whose glyph is only the question mark of the Feather `help-circle` icon, without its circle.
- The Admin Console uses the neutral look, so it already has the circle and needs no change.

### Change
- Add the neutral glyph to the local sprite `webapp/src/img/icons.svg`, with a comment that says why:

  ```xml
  <symbol id="icon-help" viewBox="0 0 24 24">
    <circle cx="12" cy="12" r="9"/>
    <path d="M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.6.3-1 .8-1 1.5v.2M12 16.5h.01"/>
  </symbol>
  ```

- Draw the Help entries of the user menu and the visitor menu from the local sprite.
  Use the local glyph mechanism that T0444 adds to `shell.js` (`LOCAL_ICONS`).
- Never edit the vendored copy under `webapp/src/vendor/design/`.
- Note in the style guide that this local glyph goes away once the bright look of support.webapp has the circle.
- Check that the wireframes draw the circle too, and correct them when they do not.
- Bump `VERSION` in `service-worker.js`, and add one `FrontEnd` entry to `CHANGELOG.md`.

### Declared Files
- `webapp/src/img/icons.svg`
- `webapp/src/js/shell.js`
- `webapp/src/service-worker.js`
- `webapp/tests/e2e/shell.spec.js`
- `docs/specs/visual-style-guide.md`
- `docs/design/ui-wireframes.html`

### Tests
- Unit: none (the entry data stays the same; only the sprite of the glyph changes)
- Integration: `shell.spec.js` checks that Help in the user menu and in the visitor menu uses `img/icons.svg#icon-help`.
- Visual: take before and after screenshots of both menus at 390 and 1280 px.

Completion check: npm --prefix webapp run test:slow -- shell.spec.js
Size estimate: 6 files, 40 lines
