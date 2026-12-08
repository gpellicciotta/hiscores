### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/GameRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/GameRoutes.java
- server/src/test/java/com/pellicciotta/hiscores/server/GameRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/GameRoutesTest.java

### Tests
- Unit: `GameRoutesTest` covers roles, `ETag`, `If-Match`, duplicate names, and soft delete and restore.
- Integration: `GameRepositoryIntegrationTest` covers create, update with revision, prune on a lower `score-count`, and permanent delete.

Completion check: `python scripts/devops.py check`
