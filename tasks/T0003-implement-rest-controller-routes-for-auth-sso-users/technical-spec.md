### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/ApiHandler.java
- server/src/main/java/com/pellicciotta/hiscores/server/HiscoresServer.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerEndToEndTest.java
- server/src/main/java/com/pellicciotta/hiscores/server/ApiRouter.java
- server/src/main/java/com/pellicciotta/hiscores/server/ApiException.java
- server/src/main/java/com/pellicciotta/hiscores/server/ApiRequest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ApiRouterTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ApiRequestTest.java

### Tests
- Unit: `ApiRouterTest` matches patterns, extracts placeholders, sorts the route index, and picks 404 versus 405.
- Unit: `ApiRequestTest` parses identifiers, query parameters, and malformed JSON into the documented error codes.
- Integration: `ServerEndToEndTest` calls `GET /api`, `GET /api/version`, and an unknown route, and checks status codes and error bodies.

Completion check: `python scripts/devops.py check`
