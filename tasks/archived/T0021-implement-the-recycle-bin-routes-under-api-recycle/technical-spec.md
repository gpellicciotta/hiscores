### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/RecycleBinRoutes.java
- server/src/test/java/com/pellicciotta/hiscores/server/RecycleBinRoutesTest.java

### Tests
- Unit: `RecycleBinRoutesTest` covers ownership, `purge-time`, permanent delete, and emptying.
- Integration: delete a game and a score, list the bin, restore one, and empty it.

Completion check: `python scripts/devops.py check`
