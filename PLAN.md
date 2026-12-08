# Project Planning
An overview of all tasks and their planning, possibly split by milestone.

## Next Milestone
- [x] T0024 Add the 30-day account purge and the two account-deletion reminder notifications.
- [!] T0008 [reason: needs review: operator approval required to cut v0.1.0 from main (tag push) and deploy to GCP production] [owner: @claude] Cut the v0.1.0 release and deploy Hiscores to production on GCP.
- [~] T0026 [owner: @claude] Fix TokenRepositoryIntegrationTest.countActiveSessions, which fails on a fresh database because other tests of its class leave sessions.
- [-] T0009 [reason: Duplicate of completed T0002; T0011, T0012, and T0013 cover the remaining schema and repository changes.] Create the MariaDB schema, migrations, and repository layer from the data model specification.
- [x] T0025 Replace schema.sql with setup-db.sql, upgrade-db.sql, drop-db.sql, Versions, and an upgrade-repository action, as in Todos and Auth.
- [x] T0013 Add recycle bin repository operations: soft delete, restore with re-ranking, purge, and 30-day job.
- [x] T0012 Add the notifications table and repository with merging and the 100-per-user cap.
- [x] T0011 Rename hiscore-count to score-count and add a revision column to games.
- [x] T0001 Bootstrap server Gradle project, MariaDB devops scripts, and support.webapp SPA skeleton.
- [x] T0002 Implement MariaDB schema and HiscoreRepository with score ranking and cutoff pruning.
- [x] T0003 Add the REST routing core: router, JSON error bodies with codes, and the GET /api route index.
- [x] T0004 Implement SPA shell, Auth sign-in flow, and API client in webapp.
- [x] T0005 Implement SPA views for dashboard, leaderboards, token score submission, and my games and scores.
- [x] T0006 Implement desktop Admin Console UI at /admin for overview, users, games, tokens, and logs.
- [x] T0007 Configure Cloud Run, Cloud SQL, Secret Manager, and CI/CD deployment pipeline.
- [x] T0010 Add the Admin Console skeleton at admin/ on support.webapp with the neutral look.
- [x] T0014 Add REST request policies: CORS, Client-Version checks with 426, and the per-IP throttle with 429.
- [x] T0015 Add user and token repositories with Bearer authentication, caller roles, and the me placeholder.
- [x] T0016 Implement the sign-in routes /api/auth-token callback, POST, and DELETE with auth-client-java.
- [x] T0017 Implement the users routes and the admin token routes under /api/users and /api/tokens.
- [x] T0018 Implement the games repository and the games routes with ETag, If-Match, and soft deletion.
- [x] T0019 Implement the add-score token routes under /api/games/{game-id}/add-score-tokens.
- [x] T0020 Implement the score routes: list, submit, get, recycle, restore, and the scores of a user.
- [x] T0021 Implement the recycle bin routes under /api/recycle-bin.
- [x] T0022 Implement the notification routes under /api/notifications.
- [x] T0023 Implement the operations routes: full status, changelog, shutdown, and in-memory log entries.

## Backlog
*(Currently no tasks)*
