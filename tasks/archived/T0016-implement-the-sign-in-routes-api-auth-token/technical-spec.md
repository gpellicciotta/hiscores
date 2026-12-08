### Declared Files
- server/build.gradle
- gradle/libs.versions.toml
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/main/java/com/pellicciotta/hiscores/server/AuthTokenRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/AuthGateway.java
- server/src/test/java/com/pellicciotta/hiscores/server/AuthTokenRoutesTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerEndToEndTest.java

### Tests
- Unit: `AuthTokenRoutesTest` uses a fake `AuthGateway` to cover first sign-in, repeat sign-in, passcode reuse, expiry, and sign-out.
- Integration: callback, exchange, an authenticated call, and sign-out against the running server.

Completion check: `python scripts/devops.py check`
