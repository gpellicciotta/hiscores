---
task: T0039
round: 1
verdict: rejected
blocking: 1
reviewer: "@codex"
reviewed_at: 2026-12-11T16:43:14Z
reviewed_commit: "191d667"
base_commit: "d232bbc"
branch: task/T0039-move-the-leaderboard-actions-into-the-three-dot
session: codex-20261211-383185
session_agent: codex
session_created_at: 2026-12-11T16:39:26Z
---
# Review Findings: Task T0039 (Round 1)

## Summary
**[Decided]** Rejected: Undo can overwrite a subsequent leaderboard size selection. The required `python scripts/devops.py check` passed.

## Defects
- **Blocking:** `webapp/src/js/views/leaderboard.js:134` reloads the size captured when the deleted row was rendered. Delete a score while showing 25, select Show top 10, then press Undo: the reload requests 25 and replaces the 10 results. The latest selection is lost. The same stale capture can affect a deletion completing after a size change.

## Process Gaps
None.

## Required Rework
- Reload scores using the current selected size after deletion and Undo. Add a regression test covering a size change between deletion and Undo.
