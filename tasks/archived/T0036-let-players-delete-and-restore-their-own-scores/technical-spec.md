### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/ScoreRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoreRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/RecycleBinRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/NotificationRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/SchemaManager.java
- server/src/main/java/com/pellicciotta/hiscores/server/Versions.java
- server/src/main/resources/sql/mysql/setup-db.sql
- server/src/main/resources/sql/mysql/upgrade-db.sql
- docs/specs/rest-api-spec.md
- docs/specs/data-model-spec.md
- CHANGELOG.md

### Baseline
Follow `ScoreRoutes` and the existing upgrade scripts. See `docs/specs/rest-api-spec.md` for the single-entry routes.

Decisions per screen: `docs/design/ui-review-2026-12-09.md`.

### Tests
- Unit: route tests cover own, foreign, owner, and administrator delete and restore, and each batch route with mixed outcomes.
- Integration: a repository integration test upgrades a 0.1 database and runs the delete, restore, and batch flows.

Completion check: `python scripts/devops.py check`
