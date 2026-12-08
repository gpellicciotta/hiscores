### Declared Files
- server/src/main/resources/schema.sql
- server/src/main/java/com/pellicciotta/hiscores/server/NotificationRepository.java
- server/src/test/java/com/pellicciotta/hiscores/server/NotificationRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/SchemaScriptTest.java

### Tests
- Unit: `SchemaScriptTest` finds the `notifications` table with its columns and cascade.
- Integration: `NotificationRepositoryIntegrationTest` merges two unread `score-submitted` notifications of one game and drops the oldest at 101.

Completion check: `python scripts/devops.py check`
