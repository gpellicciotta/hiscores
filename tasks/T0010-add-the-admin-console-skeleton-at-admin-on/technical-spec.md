## Technical Specifications

### Declared Files
- admin/ (new app: index.html, css/style.css, js/main.js, js/screens.js, scripts/serve.mjs, vendored neutral look, tests)
- webapp/src/js/api.js, webapp/src/service-worker.js
- scripts/devops.py, scripts/bootstrap-dev-environment.py
- server/src/test/java/com/pellicciotta/hiscores/server/AdminAppServingTest.java
- docs/devops.md, docs/specs/admin-spec.md, docs/specs/visual-style-guide.md, docs/design/ui-wireframes.html, CHANGELOG.md

### Tests
- Unit: admin screens, dev server path mapping, page and version consistency; api client clientName; script runner covers admin.
- Integration: Playwright sign-in, routing, access-denied, sign-out, 401; Java server serves the real admin directory.

Completion check: python scripts/devops.py check

Size note: above the large line mostly through new files, which the sizing rules do not count; vendored files come from `node bin/cli.mjs vendor --look neutral --to vendor/design --styles css` of support.webapp v0.6.0.
