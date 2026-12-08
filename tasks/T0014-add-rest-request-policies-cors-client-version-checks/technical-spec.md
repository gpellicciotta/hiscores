### Declared Files
- server/src/main/java/com/pellicciotta/hiscores/server/ServerConfig.java
- server/src/main/java/com/pellicciotta/hiscores/server/ApiHandler.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerConfigTest.java
- server/src/main/java/com/pellicciotta/hiscores/server/CorsPolicy.java
- server/src/main/java/com/pellicciotta/hiscores/server/ClientVersionPolicy.java
- server/src/main/java/com/pellicciotta/hiscores/server/RequestThrottle.java
- server/src/test/java/com/pellicciotta/hiscores/server/RequestPoliciesTest.java
- docs/specs/rest-api-spec.md

### Tests
- Unit: `RequestPoliciesTest` covers origin echo, preflight, version comparison with the exempt routes, and throttle window reset.
- Integration: a request from a listed origin gets the CORS headers, and a `Client-Version` below the minimum gets `426`.

Completion check: `python scripts/devops.py check`
