## Technical Specifications

Implements the schema and retention rules of `docs/specs/data-model-spec.md` (`R6`, `R13`).

### Declared Files
- server/src/main/resources/schema.sql
- server/src/main/java/com/pellicciotta/hiscores/server/ScoreEntry.java
- server/src/main/java/com/pellicciotta/hiscores/server/ScoreRanking.java
- server/src/main/java/com/pellicciotta/hiscores/server/AddScoreResult.java
- server/src/main/java/com/pellicciotta/hiscores/server/ConnectionSource.java
- server/src/main/java/com/pellicciotta/hiscores/server/SchemaInstaller.java
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoreRepository.java
- server/src/test/java/com/pellicciotta/hiscores/server/ScoreRankingTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/SchemaScriptTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/HiscoreRepositoryIntegrationTest.java
- docs/specs/data-model-spec.md, docs/devops.md, CHANGELOG.md

### Tests
- Unit: `ScoreRankingTest` covers ordering (score, achievement time, creation time, id), rank, cutoff, and pruning; `SchemaScriptTest` checks tables, kebab-case names, and `utf8mb4_bin`.
- Integration: `HiscoreRepositoryIntegrationTest` (slow, real MariaDB) installs the schema twice, then adds, ranks, and prunes scores and shrinks `hiscore-count`.

Completion check: `./gradlew :server:test :server:slowTest` with `HISCORES_TEST_DB_JDBC_URL` set.
