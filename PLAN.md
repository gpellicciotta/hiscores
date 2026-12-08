# Project Planning
An overview of all tasks and their planning, possibly split by milestone.

## Next Milestone
- [ ] T0013 [needs: T0011] Add recycle bin repository operations: soft delete, restore with re-ranking, purge, and 30-day job.
- [ ] T0012 [needs: T0011] Add the notifications table and repository with merging and the 100-per-user cap.
- [~] T0011 [owner: @claude] Rename hiscore-count to score-count and add a revision column to games.
- [x] T0001 Bootstrap server Gradle project, MariaDB devops scripts, and support.webapp SPA skeleton.
- [x] T0002 Implement MariaDB schema and HiscoreRepository with score ranking and cutoff pruning.
- [ ] T0003 Add the REST routing core: router, JSON error bodies with codes, and the GET /api route index.
- [ ] T0004 Implement SPA shell, Auth sign-in flow, and API client in webapp.
- [ ] T0005 [needs: T0004, T0016, T0018, T0019, T0020, T0021, T0022] Implement SPA views for dashboard, leaderboards, token score submission, and my games and scores.
- [ ] T0006 [needs: T0010, T0017, T0018, T0019, T0023] Implement desktop Admin Console UI at /admin for overview, users, games, tokens, and logs.
- [ ] T0007 [needs: T0005, T0006] Configure Cloud Run, Cloud SQL, Secret Manager, and CI/CD deployment pipeline.
- [ ] T0008 [needs: T0004, T0005, T0006, T0007, T0014, T0024] Cut the v0.1.0 release and deploy Hiscores to production on GCP.
- [ ] T0010 Add the Admin Console skeleton at admin/ on support.webapp with the neutral look.
- [ ] T0014 [needs: T0003] Add REST request policies: CORS, Client-Version checks with 426, and the per-IP throttle with 429.
- [ ] T0015 [needs: T0003] Add user and token repositories with Bearer authentication, caller roles, and the me placeholder.
- [ ] T0016 [needs: T0015, T0014] Implement the sign-in routes /api/auth-token callback, POST, and DELETE with auth-client-java.
- [ ] T0017 [needs: T0015] Implement the users routes and the admin token routes under /api/users and /api/tokens.
- [ ] T0018 [needs: T0015, T0011, T0013, T0012] Implement the games repository and the games routes with ETag, If-Match, and soft deletion.
- [ ] T0019 [needs: T0018] Implement the add-score token routes under /api/games/{game-id}/add-score-tokens.
- [ ] T0020 [needs: T0019, T0012, T0013] Implement the score routes: list, submit, get, recycle, restore, and the scores of a user.
- [ ] T0021 [needs: T0020] Implement the recycle bin routes under /api/recycle-bin.
- [ ] T0022 [needs: T0012, T0015] Implement the notification routes under /api/notifications.
- [ ] T0023 [needs: T0003, T0015] Implement the operations routes: full status, changelog, shutdown, and in-memory log entries.
- [ ] T0024 [needs: T0017, T0012, T0013] Add the 30-day account purge and the two account-deletion reminder notifications.

## Backlog
- [-] T0009 [reason: Duplicate of completed T0002; T0011, T0012, and T0013 cover the remaining schema and repository changes.] Create the MariaDB schema, migrations, and repository layer from the data model specification.
