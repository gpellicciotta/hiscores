---
id: T0035
owner: "@claude"
session: claude-20261209-c42eb9
needs: []
branch: task/T0035-redraw-the-web-app-wireframes-with-the-todos
worktree: .plan/work/T0035-redraw-the-web-app-wireframes-with-the-todos
status: active
started_at: "2026-12-09T19:24:21Z"
ended_at: —
review: human
preview: none
protocol: standard
---
# T0035: Redraw the web app wireframes with the Todos UI patterns and the review decisions of 2026-12-09

## Goals
Update `docs/design/ui-wireframes.html` to every decision in docs/design/ui-review-2026-12-09.md, taking Todos (`../todos.webapp`) as the baseline for the search-and-add bar, settings and account, recycle bin, help, inbox, and side bar.
Show each changed screen and state at phone and desktop width.
Update `docs/specs/visual-style-guide.md` for the local components and the dropped Danger zones.
Change no application code.
Completion check: `python scripts/devops.py check`
Size estimate: 4 files, 400 lines

### Declared Files
- docs/design/ui-wireframes.html
- docs/specs/visual-style-guide.md
- docs/requirements.md
- CHANGELOG.md

## Task Execution Steps
- [ ] **[Read]**      Read docs/design/ui-review-2026-12-09.md and the Todos sources named in the technical spec.
- [ ] **[Implement]** Author failing tests for the new behavior.
- [ ] **[Verify]**    Run the new tests and confirm they fail.
- [ ] **[Implement]** Redraw the screens and update the visual style guide.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and screenshot the screens at phone and desktop width, light and dark.
- [ ] **[Doc]**       Update CHANGELOG.md and the affected documents.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-09] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-09] **[Review]**
  Review raised from agent to human.

