### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/ScoreRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/Notifier.java
- server/src/test/java/com/pellicciotta/hiscores/server/ScoreRoutesTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerEndToEndTest.java

### Tests
- Unit: `ScoreRoutesTest` covers both token styles, placement and `202`, delete, restore, and does-not-place.
- Integration: submit, list, delete, and restore a score through the running server.

Completion check: `python scripts/devops.py check`
