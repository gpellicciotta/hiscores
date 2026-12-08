# Project Planning
An overview of all tasks and their planning, possibly split by milestone.

## Next Milestone
- [ ] T0013 [needs: T0011] Add recycle bin repository operations: soft delete, restore with re-ranking, purge, and 30-day job.
- [ ] T0012 [needs: T0011] Add the notifications table and repository with merging and the 100-per-user cap.
- [~] T0011 [owner: @claude] Rename hiscore-count to score-count and add a revision column to games.
- [x] T0001 Bootstrap server Gradle project, MariaDB devops scripts, and support.webapp SPA skeleton.
- [x] T0002 Implement MariaDB schema and HiscoreRepository with score ranking and cutoff pruning.
- [ ] T0003 [needs: T0011, T0012, T0013] Implement REST controller routes for Auth SSO, users, games, sharing tokens, and scores.
- [ ] T0004 Implement SPA shell, Auth sign-in flow, and API client in webapp.
- [ ] T0005 [needs: T0003, T0004] Implement SPA views for dashboard, leaderboards, token score submission, and my games and scores.
- [ ] T0006 [needs: T0003] Implement desktop Admin Console UI at /admin for overview, users, games, tokens, and logs.
- [ ] T0007 [needs: T0005, T0006] Configure Cloud Run, Cloud SQL, Secret Manager, and CI/CD deployment pipeline.
- [ ] T0008 [needs: T0003, T0004, T0005, T0006, T0007] Cut the v0.1.0 release and deploy Hiscores to production on GCP.

## Backlog
- [ ] T0010 Add the Admin Console skeleton at admin/ on support.webapp with the neutral look.
- [-] T0009 [reason: Duplicate of completed T0002; T0011, T0012, and T0013 cover the remaining schema and repository changes.] Create the MariaDB schema, migrations, and repository layer from the data model specification.
