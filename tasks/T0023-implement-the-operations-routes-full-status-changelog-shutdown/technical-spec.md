### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/ApiHandler.java
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/StatusRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/ChangelogParser.java
- server/src/main/java/com/pellicciotta/hiscores/server/LogBuffer.java
- server/src/test/java/com/pellicciotta/hiscores/server/ChangelogParserTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/LogBufferTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerEndToEndTest.java

### Tests
- Unit: `ChangelogParserTest` covers statuses, categories, and a missing file; `LogBufferTest` covers filters, paging, and capacity.
- Integration: status, changelog, logs for an admin, and a refused shutdown without the token.

Completion check: `python scripts/devops.py check`
