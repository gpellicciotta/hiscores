## Technical Specifications
This is an owner request from 2026-12-13: the top bar of the Admin Console shows the icon of its app.
The shield icon is only for the menu items and buttons that lead to the Admin Console.

### Prerequisite
- The shared frame only takes text as its title today; support.webapp T0318 adds an option for the icon.
- Start this task once a support.webapp release holds T0318.

### Change
- Upgrade the vendored copy in `admin/vendor/design/` to that release with the vendor command, never by hand.
- Pass `/img/hiscores-icon.svg` to `createAdminConsole` in `admin/js/main.js`; the web app serves it from the site root.
- The title stays `Admin Console` (T0445), and the link name stays the title.

### Declared Files
- `admin/design.json`
- `admin/js/main.js`
- `admin/tests/e2e/console.spec.js`
- `docs/specs/admin-spec.md`
- `docs/design/ui-wireframes.html`
- `docs/devops.md`

Mechanical files: `admin/vendor/design/**`, written by the vendor command of support.webapp.

### Tests
- Unit: none (one option value that only the page shows)
- Integration: `console.spec.js` checks that the icon loads and sits before the title, signed in and signed out.

Completion check: npm --prefix admin run test:slow -- console.spec.js
Size estimate: 6 files, 40 lines
