### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/NotificationRoutes.java
- server/src/test/java/com/pellicciotta/hiscores/server/NotificationRoutesTest.java

### Tests
- Unit: `NotificationRoutesTest` covers ownership, read marking, discard, and clear-all.
- Integration: list, read, and discard notifications through the running server.

Completion check: `python scripts/devops.py check`
