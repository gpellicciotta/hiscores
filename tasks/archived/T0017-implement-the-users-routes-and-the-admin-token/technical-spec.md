### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/UserRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/TokenRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/UserRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/TokenAdminRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/Paging.java
- server/src/test/java/com/pellicciotta/hiscores/server/UserRoutesTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/TokenAdminRoutesTest.java

### Tests
- Unit: the route tests cover roles, `me`, delete and undo-delete, paging bookmarks, and the `current` flag.
- Integration: permanent delete of a user keeps their scores with a null `player-id`.

Completion check: `python scripts/devops.py check`
