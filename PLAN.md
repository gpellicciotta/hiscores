# Project Planning
An overview of all tasks and their planning, possibly split by milestone.

## Next Milestone
- [~] T0001 [owner: @claude] Bootstrap server Gradle project, MariaDB devops scripts, and support.webapp SPA skeleton.
- [ ] T0002 [needs: T0001] Implement MariaDB schema and HiscoreRepository with score ranking and cutoff pruning.
- [ ] T0003 [needs: T0002] Implement REST controller routes for Auth SSO, users, games, sharing tokens, and scores.
- [ ] T0004 [needs: T0001] Implement SPA shell, Auth sign-in flow, and API client in webapp.
- [ ] T0005 [needs: T0003, T0004] Implement SPA views for dashboard, leaderboards, token score submission, and my games and scores.
- [ ] T0006 [needs: T0003] Implement desktop Admin Console UI at /admin for overview, users, games, tokens, and logs.
- [ ] T0007 [needs: T0005, T0006] Configure Cloud Run, Cloud SQL, Secret Manager, and CI/CD deployment pipeline.
- [ ] T0008 [needs: T0001, T0002, T0003, T0004, T0005, T0006, T0007] Cut the v0.1.0 release and deploy Hiscores to production on GCP.

## Backlog
- [ ] T0010 Add the Admin Console skeleton at admin/ on support.webapp with the neutral look.
- [ ] T0009 Create the MariaDB schema, migrations, and repository layer from the data model specification.
