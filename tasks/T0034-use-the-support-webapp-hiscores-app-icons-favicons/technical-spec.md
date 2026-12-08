### Declared Files
- webapp/src/index.html
- webapp/src/manifest.webmanifest
- webapp/src/service-worker.js
- webapp/src/css/app.css
- admin/index.html
- docs/design/ui-wireframes.html
- docs/specs/visual-style-guide.md
- docs/devops.md
- CHANGELOG.md
- webapp/src/img/hiscores-icon.svg
- webapp/src/img/favicon.ico
- webapp/src/img/install/hiscores-apple-touch-icon.png
- webapp/tests/unit/precache.test.js
- webapp/tests/e2e/icons.spec.js

The PNG, ICO, and SVG files under `webapp/src/img/` are copied from `support.webapp` and are not counted.

### Tests
- Unit: `precache.test.js` fails when a file under `src/img/` that the app links is missing from `service-worker.js`.
- Integration: `icons.spec.js` loads both apps and checks the favicon, apple touch icon, brand logo, and every manifest icon answer 200 with the right type, with no console errors.

Completion check: `python scripts/devops.py check`
