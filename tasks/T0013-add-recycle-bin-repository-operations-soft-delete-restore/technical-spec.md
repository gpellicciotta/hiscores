### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoreRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/RecycleBinPurger.java
- server/src/test/java/com/pellicciotta/hiscores/server/HiscoreRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/RecycleBinPurgerTest.java

### Tests
- Unit: `RecycleBinPurgerTest` purges items whose `deletion-time` is 30 days old and keeps younger ones.
- Integration: `HiscoreRepositoryIntegrationTest` deletes, restores, and purges a score; a restore beyond `score-count` leaves it deleted.

Completion check: `python scripts/devops.py check`
