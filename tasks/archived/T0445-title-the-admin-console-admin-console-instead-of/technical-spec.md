## Technical Specifications
This is an owner request from the 2026-12-13 review of `main` at `a924637`.

### Title
- Name the Admin Console `Admin Console` everywhere it now says `Hiscores Admin`, as Auth does:
  - `TITLE` in `admin/js/main.js`, which sets the top bar brand, the gate pages, and document titles such as `Overview · Admin Console`;
  - `<title>` and the `<noscript>` text in `admin/index.html`;
  - the brand in the admin wireframes and in [admin-spec.md](../../../../docs/specs/admin-spec.md).
- Keep the technical names: `hiscores.admin` in `Client-Version`, and the theme key `hiscores-admin`.
- Keep the `Back to Hiscores` link, which still says which app the console belongs to.
- Add one `FrontEnd` entry to `CHANGELOG.md`.

### Declared Files
- `admin/index.html`
- `admin/js/main.js`
- `admin/tests/e2e/console.spec.js`
- `docs/specs/admin-spec.md`
- `docs/design/ui-wireframes.html`

### Tests
- Unit: none (the title is a constant that only the page shows)
- Integration: `console.spec.js` checks the brand text and the document title `Overview · Admin Console`, signed in and signed out.
- Visual: take before and after screenshots of the Overview screen at 1280 px.

Completion check: npm --prefix admin run test:slow -- console.spec.js
Size estimate: 5 files, 15 lines
