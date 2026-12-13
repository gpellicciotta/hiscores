## Technical Specifications
These are owner requests from the 2026-12-13 review of `main` at `a924637`, on the review instance.
The measured values below come from that instance in Chromium, light theme.

### Menu Item Hover
- The user menu has a hover ground, but it is almost invisible.
  The bright look sets `--color-surface-hover` to `--color-surface-sunken`: `#f8fafc` on the `#ffffff` menu.
- Todos uses the neutral look: `#f1f5f9` (`--gray-100`) on white, and `#1e293b` (`--gray-800`) on `#0f172a` in dark.
- Make the hover and pressed grounds of every `.menu` item as clear as in Todos, in both themes.
  - The contrast of the hover ground against the menu ground must be at least that of Todos, in light and in dark.
  - Light `#f1f5f9` gives exactly the Todos value; pick the dark value from the bright palette, such as `--slate-800`.
  - Add the value as an app-local token in `tokens.css`, and point the hover and active roles at it within `.menu` only.
  - Keep text contrast at 4.5:1 or more, also for `menu__item--danger`.
- The item of the current route (`aria-current="page"`) must also change visibly on hover.
- Cover the user menu, the visitor menu, and the three-dot menus, which all use `.menu`.
- Leave rows, the side bar, and the vendored `support.webapp` copy unchanged.

### Three-Dot Menu Links
- In the three-dot menu of a game, "Edit game", "Sharing tokens", and "Add score" are links and show an underline.
  "Show top 10" is a button and shows none.
- The design system removes the underline only inside `.account-menu__panel`.
- Remove the underline from every link item of a `.menu`, so links and buttons look the same.
- Keep them links, so opening in a new tab still works. Add no icons.

### Admin Console Icon
- Use the shield with a check mark that Auth shows for its Admin Console, instead of the gear that Settings also uses.
- Copy the `icon-admin` symbol of `auth/webapp/img/app-icons.svg` into the local sprite `webapp/src/img/icons.svg`:

  ```xml
  <symbol id="icon-admin" viewBox="0 0 24 24">
    <path d="M12 3l8 3v6c0 4.5-3.4 8.2-8 9-4.6-.8-8-4.5-8-9V6Z"/>
    <path d="M9 12l2 2 4-4"/>
  </symbol>
  ```

- Show it in both places that use `ADMIN_CONSOLE` in `shell.js`: the user menu and the end of the side bar, also in the rail.
- Reuse the local sprite glyph builder of `view-actions.js` instead of writing a second one.

### Settings Card Order
- Signed in: Account, Appearance, Danger zone.
- Signed in with the account marked for deletion: Account, Appearance; the Danger zone stays hidden as today.
- Visitor: Account, Appearance.
- This replaces the choice "the account card last" of the 2026-12-09 review.
  Leave [ui-review-2026-12-09.md](../../../../docs/design/ui-review-2026-12-09.md) as the record of that day.
- Change the DOM order, not the visual order with CSS, so keyboard and screen reader order match.

### Documentation
- `visual-style-guide.md`: the `account-cards` entry, the Settings deviations, the new token, the menu rules, and the new glyph.
- `ui-wireframes.html`: the Settings card order, and the shield in the user menu and the side bar.
- `CHANGELOG.md`: one `FrontEnd` entry.
- Bump `VERSION` in `service-worker.js`, since precached files change.

### Declared Files
- `webapp/src/css/app.css`
- `webapp/src/css/tokens.css`
- `webapp/src/img/icons.svg`
- `webapp/src/js/shell.js`
- `webapp/src/js/view-actions.js`
- `webapp/src/js/views/account.js`
- `webapp/src/service-worker.js`
- `webapp/tests/unit/shell.test.js`
- `webapp/tests/unit/account.test.js`
- `webapp/tests/e2e/shell.spec.js`
- `webapp/tests/e2e/account.spec.js`
- `docs/specs/visual-style-guide.md`
- `docs/design/ui-wireframes.html`

### Tests
- Unit: `menuEntries` and `sidebarEntries` give Admin Console the shield, and `settingsCardNames` lists Account before Appearance.
- Integration: `shell.spec.js` hovers items of the user menu and of a game's three-dot menu in light and dark.
  It checks the hover ground against the menu ground, and that link and button items have the same computed text style without underline.
- Integration: `shell.spec.js` checks that the Admin Console entries of the user menu and the side bar use `#icon-admin`.
- Integration: `account.spec.js` checks the card order for a signed-in user, a marked account, and a visitor.
- Visual: take before and after screenshots of both menus with a hovered item, and of Settings, at 390 and 1280 px, light and dark.

Completion check: npm --prefix webapp run test:slow -- shell.spec.js account.spec.js
Size estimate: 13 files, 220 lines
Size note: all four changes are small fixes to one interface, the web app shell and Settings; half of the files are their tests and docs.
