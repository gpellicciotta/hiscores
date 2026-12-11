## Technical Specifications

### Source Decision
- Todos T0440 (`../todos.webapp/.plan/tasks/T0440-move-the-utility-view-close-button-into-the.md`), commit `e7c98946` in `../todos.webapp`.
- Todos spec: `../todos.webapp/docs/specs/ui-design.md`, section Exit Control Research and Options.
- Todos wireframes: `../todos.webapp/docs/design/ui-wireframes.html`.

### Required Design
- Settings, Recycle bin, Help, Inbox, and Sharing tokens show the close button in the top bar actions.
  - It sits right before the account button, after the inbox bell and any three-dot view menu.
  - It is an `.icon-button` with the `close` glyph, the same size as the other top bar icon buttons.
  - Primary views (Dashboard, Leaderboard, My games, My scores, editors) show no close button.
- Remove the in-view close button (`view-header--closable`) and the room it took above the content.
- Keep Escape, the return target, and every accessible name; the tooltip uses the accessible name.
- At 360, 390, and 1280 px, the title truncates before any top bar button moves or clips.
- Update the `view-header--closable` entry in `docs/specs/visual-style-guide.md` to the top-bar close button.

### Tests
- Unit test: none (design documents only; no application code changes).
- Integration: open every affected wireframe state at 360, 390, and 1280 px, light and dark, and confirm the close button position, no overflow, and no console errors.

Completion check: `python scripts/devops.py check`
