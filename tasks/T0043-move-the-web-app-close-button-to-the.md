---
id: T0043
owner: "@claude-code"
needs: []
branch: —
worktree: —
status: completed
started_at: "2026-12-11T14:26:03Z"
ended_at: "2026-12-11T14:46:18Z"
review: agent
preview: none
protocol: standard
review_status: approved
review_round: 1
review_requested_at: "2026-12-11T14:43:08Z"
reviewed_by: "@gemini"
review_session: antigravity-20261211-21d597
completion-commit: 0975dee268b7f6903225cf39b54fe9ffdef03f38
---
# T0043: Move the web app close button to the position Todos settles on in its current redesign

## Goals
Redraw the close button of Settings, Recycle bin, Help, Inbox, and Sharing tokens per Todos T0440.
It becomes a borderless top-bar icon button right before the account button, after the bell and three-dot menu.
Remove the in-view close button and its room; keep Escape, the return target, and accessible names.
The owner approved the T0035 wireframes on 2026-12-11 except this position.
Change only design documents, no application code.
Completion check: `python scripts/devops.py check`
Size estimate: 2 files, 120 lines

### Declared Files
- docs/design/ui-wireframes.html
- docs/specs/visual-style-guide.md
- CHANGELOG.md

## Task Execution Steps
- [x] **[Read]**      Read Todos T0440, its wireframes, and the hiscores wireframes and visual style guide.
- [x] **[Verify]**    Screenshot the affected wireframe states before the change at 390 and 1280 px.
- [x] **[Implement]** Move the close button into the top bar in the wireframes and style guide.
- [x] **[Verify]**    Screenshot at 360, 390, and 1280 px, light and dark, and run the check.
- [x] **[Doc]**       Update CHANGELOG.md.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-12-11] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-11] **[Read]**
  Read Todos T0440, commit e7c98946, and the hiscores wireframes; fast-forwarded the worktree branch to main to include T0035.

- [2026-12-11] **[Verify]**
  Captured ten before screenshots at 390 and 1280 px; the close check failed as expected on all 60 utility states.
  - Close sits in the view header, not the top bar.

- [2026-12-11] **[Implement]**
  Moved the close button into the top bar before the account button and removed view-header--closable from the wireframes.
  - Added app__view-close and a brand-name truncation guard.
  - Replaced the style guide entry with app__view-close.

- [2026-12-11] **[Verify]**
  Checked 228 states at 360, 390, and 1280 px in light and dark with no failures; see validation-proof.md.
  - Thirty after screenshots; no overflow or console errors.
  - Markdown lint passed; full check left to the parent session.

- [2026-12-11] **[Doc]**
  Added a Docs line under v0.2.1-pre in CHANGELOG.md and linked the screenshots.
  - [Recycle bin 360 after](T0043-move-the-web-app-close-button-to-the/after-recycle-bin-360-light.png).
  - [Settings 390 before](T0043-move-the-web-app-close-button-to-the/before-settings-390-light.png).
  - [Settings 390 after](T0043-move-the-web-app-close-button-to-the/after-settings-390-light.png).

- [2026-12-11] **[Verify]**
  Recorded task outcomes.
  - Files touched: 2.
  - Lines touched: 62.
  - Reopenings: 0.

- [2026-12-11] **[Verify]**
  Merged the design commit onto main as 0975dee and passed python scripts/devops.py check.
  - Proof appended to validation-proof.md.

- [2026-12-11] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-11] **[Review]**
  Round 1 approved by @gemini: Approved commit `0975dee` (note: the review prompt listed intermediate commit `ea66e24` from `main`, while `0975dee` is the actual T0043 commit.
  - Findings: [review-findings-1.md](T0043-move-the-web-app-close-button-to-the/review-findings-1.md).

- [2026-12-11] **[Complete]**
  Task completed successfully.

