### Declared Files
- server/src/main/resources/schema.sql
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoreRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/ScoreRanking.java
- server/src/test/java/com/pellicciotta/hiscores/server/HiscoreRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ScoreRankingTest.java

### Tests
- Unit: `ScoreRankingTest` names the retention parameter `scoreCount` and keeps the ordering rules green.
- Integration: `HiscoreRepositoryIntegrationTest` inserts games with `score-count`, shrinks it, and checks pruning; a new game has `revision` 1.

Completion check: `python scripts/devops.py check`
