---
id: T0008
owner: "@claude"
session: claude-20261208-842d29
needs: []
branch: task/T0008-cut-the-v0-1-0-release-and-deploy
worktree: .plan/work/T0008-cut-the-v0-1-0-release-and-deploy
status: completed
started_at: "2026-12-08T15:57:17Z"
ended_at: "2026-12-08T20:35:38Z"
review: agent
preview: none
protocol: standard
usage:
  worker: {turns: 1, duration_s: 196.5, input: 26, output: 4057, cache_read: 532495, cache_write: 48149}
work_duration: 211.7
review_status: approved
review_round: 1
review_requested_at: "2026-12-08T20:31:29Z"
reviewed_by: "@gemini"
review_session: antigravity-20261208-c8096c
completion-commit: ef4d74a2fcbf73947bbf2936b095da212a361a08
---
# T0008: Cut the v0.1.0 release and deploy Hiscores to production on GCP

## Goals
Cut the first `v0.1.0` release and deploy Hiscores to production on Google Cloud Platform.
Verify production health, Auth SSO sign-in, Cloud SQL persistence, and the `/admin` console after deployment.
See [technical-spec.md](T0008-cut-the-v0-1-0-release-and-deploy/technical-spec.md).

## Task Execution Steps
- [x] **[Read]**      Inspect `CHANGELOG.md`, `docs/devops.md`, and `scripts/devops.py` release and deploy commands.
- [x] **[Verify]**    Run `python scripts/devops.py check` and `release --dry-run` on clean `main`.
- [x] **[Implement]** Cut the `v0.1.0` release using `python scripts/devops.py release --yes` with approval.
- [x] **[Verify]**    Preview production deployment with `python scripts/devops.py deploy v0.1.0 --dry-run`.
- [x] **[Implement]** Deploy `v0.1.0` to GCP production using `python scripts/devops.py deploy v0.1.0 --yes`.
- [x] **[Verify]**    Smoke-test production `/`, `/admin`, `/api/health`, and Auth SSO sign-in flow.
- [x] **[Doc]**       Record release tag, production URL, and verification output in `validation-proof.md`.
- [x] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-11-24] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Verify]**
  Check passes in worktree; release dry-run needs branch main and operator approval to cut and deploy.
  - release --yes, tag push, deploy not run.
  - See validation-proof.md.

- [2026-12-08] **[Verify]**
  Released v0.1.1 and deployed it to production; v0.1.0 was cut but never deployed.
  - CI green on tag; revision hiscores-00001-wtz serves traffic.
  - Smoke tests and Auth sign-in passed on hiscores.pellicciotta.com.

- [2026-12-08] **[Doc]**
  Steps ran for v0.1.1, which replaced v0.1.0 after CI failed on the v0.1.0 tag; see validation-proof.md.

- [2026-12-08] **[Implement]**
  Cut release v0.1.1 with release --yes; tag on commit 735f6fc, GitHub release created.

- [2026-12-08] **[Implement]**
  Deployed v0.1.1 with deploy --yes after fixing the Windows env var delimiter; revision hiscores-00001-wtz.

- [2026-12-08] **[Verify]**
  Production smoke tests on hiscores.pellicciotta.com passed, and operator confirmed Auth sign-in.

- [2026-12-08] **[Review]**
  Round 1 requested (mode: agent).

- [2026-12-08] **[Review]**
  Round 1 approved by @gemini: Approved with zero blocking defects.
  - Findings: [review-findings-1.md](T0008-cut-the-v0-1-0-release-and-deploy/review-findings-1.md).

- [2026-12-08] **[Complete]**
  Task completed successfully.

