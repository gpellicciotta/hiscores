### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/RecycleBinPurger.java
- server/src/main/java/com/pellicciotta/hiscores/server/UserRepository.java
- server/src/test/java/com/pellicciotta/hiscores/server/RecycleBinPurgerTest.java

### Tests
- Unit: `RecycleBinPurgerTest` covers the purge day, both reminder days, and no repeated reminders.
- Integration: a purged account leaves its scores with a null `player-id`.

Completion check: `python scripts/devops.py check`
