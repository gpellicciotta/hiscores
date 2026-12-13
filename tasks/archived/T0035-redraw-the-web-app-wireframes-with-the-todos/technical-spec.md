### Declared Files
- docs/design/ui-wireframes.html
- docs/specs/visual-style-guide.md
- docs/requirements.md
- CHANGELOG.md

### Baseline
Todos sources are under `../todos.webapp/src/`. See `js/ui/layout.js`, `js/views/lists.js`, `js/views/add-bar.js`, `js/views/settings.js`, `js/views/recycle-bin.js`, `js/views/help.js`, `js/ui/inbox.js`.

Decisions per screen: `docs/design/ui-review-2026-12-09.md`.

### Tests
- Unit: none, since only documents change; a Playwright script renders every wireframe state without console errors.
- Integration: every changed screen renders at both widths in both themes without horizontal scrolling.

Completion check: `python scripts/devops.py check`
