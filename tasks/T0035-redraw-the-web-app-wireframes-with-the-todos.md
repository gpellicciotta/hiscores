---
id: T0035
owner: "@gemini"
session: antigravity-20261209-c06603
needs: []
branch: task/T0035-redraw-the-web-app-wireframes-with-the-todos
worktree: .plan/work/T0035-redraw-the-web-app-wireframes-with-the-todos
status: completed
started_at: "2026-12-09T19:24:21Z"
ended_at: "2026-12-11T14:14:44Z"
review: human
preview: none
protocol: standard
usage:
  worker: {turns: 2, duration_s: 1246.5, input: 527172, output: 92249, cache_read: 23915312, cache_write: 0}
work_duration: 1272.8
contributors: "@claude"
review_status: approved
review_round: 1
review_requested_at: "2026-12-09T19:45:32Z"
reviewed_by: "@gpellicciotta"
completion-commit: 3a02f42d49a7ec39e5b58acb3f7105ac721d0d2b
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
- [x] **[Read]**      Read docs/design/ui-review-2026-12-09.md and the Todos sources named in the technical spec.
- [x] **[Implement]** Author failing tests for the new behavior.
- [x] **[Verify]**    Run the new tests and confirm they fail.
- [x] **[Implement]** Redraw the screens and update the visual style guide.
- [x] **[Verify]**    Run `python scripts/devops.py check` and screenshot the screens at phone and desktop width, light and dark.
- [x] **[Doc]**       Update CHANGELOG.md and the affected documents.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-09] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-09] **[Review]**
  Review raised from agent to human.

- [2026-12-09] **[Implement]**
  Redrew web app wireframes with Todos patterns and updated visual-style-guide, requirements, and CHANGELOG. Size note: cohesive redraw across the single wireframe file.

- [2026-12-09] **[Verify]**
  Verified all wireframe states at phone and desktop widths in light and dark themes and passed python scripts/devops.py check.
  - Before: before-dashboard-desktop-light.png, before-recycle-bin-desktop-light.png.
  - After: after-dashboard-desktop-light.png, after-recycle-bin-desktop-light.png.
  - Proof recorded in validation-proof.md.

- [2026-12-09] **[Verify]**
  Recorded task outcomes.
  - Files touched: 3.
  - Lines touched: 584.
  - Reopenings: 0.

- [2026-12-09] **[Read]**
  Read ui-review-2026-12-09.md, the Todos baseline sources, and live Hiscores views.

- [2026-12-09] **[Doc]**
  Updated CHANGELOG.md, visual-style-guide.md, and requirements.md with review decisions and linked before/after screenshots.
  - Before: [before-dashboard-desktop-light.png](T0035-redraw-the-web-app-wireframes-with-the-todos/before-dashboard-desktop-light.png).
  - After: [after-dashboard-desktop-light.png](T0035-redraw-the-web-app-wireframes-with-the-todos/after-dashboard-desktop-light.png).

- [2026-12-09] **[Review]**
  Round 1 requested (mode: human).

- [2026-12-11] **[Review]**
  Round 1 approved by @gpellicciotta.

- [2026-12-11] **[Complete]**
  Task completed successfully.

