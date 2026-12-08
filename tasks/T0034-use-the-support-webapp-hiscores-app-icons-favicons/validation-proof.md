## Walkthrough & Validation
### Summary
- Copied the v0.6.0 `support.webapp` Hiscores hexagon icons once into `webapp/src/`: `blue-flat` for `favicon.ico`, `img/hiscores-icon.svg`, and the 256 px Auth logo PNG; `blue-dimensional` under `img/install/` for the Apple touch icon and 192/512 px `any` and `maskable` manifest PNGs.
- Wired favicons, Apple touch icon, `theme-color`, and the 32 px top-bar brand logo (`app__brand-logo`) into the web app, shared root icon links and `theme-color` into the Admin Console, inline logo into the UI wireframes, and removed `app-icon.svg` from both apps.
- Added `.ico` MIME type handling to both dev servers and `WebAppHandler`, served `/admin` in `webapp/scripts/serve.mjs`, bumped service worker `VERSION` to `12`, and updated `CHANGELOG.md`, `docs/specs/visual-style-guide.md`, and `docs/devops.md`.

### Red-Phase Verification
Command: `npx vitest run tests/unit/precache.test.js` (in `webapp/`, exit code `1`)
```text
 ❯ tests/unit/precache.test.js (6 tests | 4 failed) 32ms
   ✓ service worker precache (2)
   ❯ app icons (4)
     × links favicon.ico, the blue-flat SVG, the blue-dimensional apple touch icon, theme-color, and the 32 px brand logo 11ms
     × uses the six-frame blue-flat ICO, blue-flat SVG, 256 px Auth logo PNG, and 180 px apple touch icon 2ms
     × lists the blue-dimensional 192 and 512 px any and maskable PNGs in manifest.webmanifest 1ms
     × removes the old app-icon.svg files and all references to them 1ms
[... 72 lines omitted ...]
 Test Files  1 failed (1)
      Tests  4 failed | 2 passed (6)
```

Command: `npx playwright test tests/e2e/icons.spec.js --project=desktop-light` (in `webapp/` with `NO_PROXY=127.0.0.1,localhost`, exit code `1`)
```text
Running 2 tests using 2 workers
  ✘  1 [desktop-light] › tests\e2e\icons.spec.js:83:1 › Admin Console serves the shared favicon, SVG icon, and apple touch icon without errors (307ms)
  ✘  2 [desktop-light] › tests\e2e\icons.spec.js:45:1 › web app serves the favicon, SVG icon, apple touch icon, manifest icons, Auth logo, and 32 px brand logo (521ms)
[... 32 lines omitted ...]
  2 failed
```

Command: `npx vitest run tests/unit/page.test.js` (in `admin/`, exit code `1`)
```text
 ❯ tests/unit/page.test.js (5 tests | 1 failed) 12ms
   ❯ the page (2)
     × loads its files by absolute root URLs, with admin assets under /admin/, so /admin without a slash works too 6ms
[... 14 lines omitted ...]
 Test Files  1 failed (1)
      Tests  1 failed | 4 passed (5)
```

### Green-Phase Verification
Command: `python scripts/devops.py check` (with `NO_PROXY=127.0.0.1,localhost`, exit code `0`)
```text
All 11 markdown files passed linting.
All checks passed!
10 files already formatted
[... 19 lines omitted ...]
BUILD SUCCESSFUL in 8s
[... 13 lines omitted ...]
integrity: PASS
conformance: PASS
[... 4 lines omitted ...]
integrity: PASS
conformance: PASS
[... 18 lines omitted ...]
 Test Files  13 passed (13)
      Tests  185 passed (185)
[... 14 lines omitted ...]
 Test Files  5 passed (5)
      Tests  38 passed (38)
[... 15 lines omitted ...]
============================= 63 passed in 2.04s ==============================
[... 553 lines omitted ...]
  548 passed (2.4m)
[... 69 lines omitted ...]
  64 passed (17.8s)
[... 4622 lines omitted ...]
BUILD SUCCESSFUL in 21s
```

### Visual UI Verification
Both apps and the UI wireframes returned HTTP 200 (or loaded directly as a file) with zero console errors, page errors, failed requests, or HTTP 400+ responses in light and dark themes:
- Web app light: [before](webapp-before-light.png) / [after](webapp-after-light.png)
- Web app dark: [before](webapp-before-dark.png) / [after](webapp-after-dark.png)
- Admin Console light: [before](admin-before-light.png) / [after](admin-after-light.png)
- Admin Console dark: [before](admin-before-dark.png) / [after](admin-after-dark.png)
- UI wireframes light: [before](wireframes-before-light.png) / [after](wireframes-after-light.png)
- UI wireframes dark: [before](wireframes-before-dark.png) / [after](wireframes-after-dark.png)
