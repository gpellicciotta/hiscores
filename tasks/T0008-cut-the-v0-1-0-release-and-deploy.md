---
id: T0008
owner: "@claude"
session: claude-20261208-842d29
needs: []
branch: task/T0008-cut-the-v0-1-0-release-and-deploy
worktree: .plan/work/T0008-cut-the-v0-1-0-release-and-deploy
status: suspended
started_at: "2026-12-08T15:57:17Z"
ended_at: —
review: agent
preview: none
protocol: standard
---
# T0008: Cut the v0.1.0 release and deploy Hiscores to production on GCP

## Goals
Cut the first `v0.1.0` release and deploy Hiscores to production on Google Cloud Platform.
Verify production health, Auth SSO sign-in, Cloud SQL persistence, and the `/admin` console after deployment.
See [technical-spec.md](T0008-cut-the-v0-1-0-release-and-deploy/technical-spec.md).

## Task Execution Steps
- [x] **[Read]**      Inspect `CHANGELOG.md`, `docs/devops.md`, and `scripts/devops.py` release and deploy commands.
- [ ] **[Verify]**    Run `python scripts/devops.py check` and `release --dry-run` on clean `main`.
- [ ] **[Implement]** Cut the `v0.1.0` release using `python scripts/devops.py release --yes` with approval.
- [ ] **[Verify]**    Preview production deployment with `python scripts/devops.py deploy v0.1.0 --dry-run`.
- [ ] **[Implement]** Deploy `v0.1.0` to GCP production using `python scripts/devops.py deploy v0.1.0 --yes`.
- [ ] **[Verify]**    Smoke-test production `/`, `/admin`, `/api/health`, and Auth SSO sign-in flow.
- [ ] **[Doc]**       Record release tag, production URL, and verification output in `validation-proof.md`.
- [ ] **[Review]**    Obtain review approval of the finished work before completion.

## Execution Log
- [2026-11-24] **[Doc]**
  Companion task file scaffolded at task creation.

- [2026-12-08] **[Verify]**
  Check passes in worktree; release dry-run needs branch main and operator approval to cut and deploy.
  - release --yes, tag push, deploy not run.
  - See validation-proof.md.

