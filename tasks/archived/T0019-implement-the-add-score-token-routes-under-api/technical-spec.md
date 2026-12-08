### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/AddScoreTokenRoutes.java
- server/src/test/java/com/pellicciotta/hiscores/server/AddScoreTokenRoutesTest.java

### Tests
- Unit: `AddScoreTokenRoutesTest` covers roles, secret presence, revoke, revoke-all, and paging.
- Integration: create a token and use it as the `Authorization` of a score submission once T0020 lands.

Completion check: `python scripts/devops.py check`
