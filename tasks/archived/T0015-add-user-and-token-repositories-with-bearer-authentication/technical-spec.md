### Declared Files
- server/src/main/resources/schema.sql
- server/src/main/java/com/pellicciotta/hiscores/server/ApiRouter.java
- server/src/test/java/com/pellicciotta/hiscores/server/MariaDbIntegrationTest.java
- server/src/main/java/com/pellicciotta/hiscores/server/UserRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/TokenRepository.java
- server/src/main/java/com/pellicciotta/hiscores/server/Authenticator.java
- server/src/main/java/com/pellicciotta/hiscores/server/Caller.java
- server/src/test/java/com/pellicciotta/hiscores/server/UserRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/TokenRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/AuthenticatorTest.java
- docs/specs/data-model-spec.md

### Tests
- Unit: `AuthenticatorTest` checks each role against a valid, expired, wrong-type, and missing token, and the `me` placeholder.
- Integration: the repository tests create, find, list, revoke, and expire users and tokens on MariaDB.

Completion check: `python scripts/devops.py check`
