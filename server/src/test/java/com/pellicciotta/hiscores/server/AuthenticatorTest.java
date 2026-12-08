package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.TokenRepository.Type;
import com.pellicciotta.hiscores.server.UserRepository.User;
import com.pellicciotta.support.http.Request;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AuthenticatorTest {
  private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
  private static final Instant PAST = Instant.parse("2026-11-30T10:00:00Z");
  private static final Instant FUTURE = Instant.parse("2026-12-24T10:00:00Z");

  private final Map<String, Token> tokens = new HashMap<>();
  private final Map<Long, User> users = new HashMap<>();
  private final Authenticator authenticator =
      new Authenticator(tokens::get, users::get, Clock.fixed(NOW, ZoneOffset.UTC));

  private User user(long id, String... realms) {
    User user = new User(id, 900 + id, "User " + id, "user" + id + "@example.com", List.of(realms), "UTC", PAST, PAST,
        null);
    users.put(id, user);
    return user;
  }

  private Token session(String secret, long userId, Instant expiry) {
    Token token = new Token(10 + userId, Type.SESSION, userId, secret, null, PAST, PAST, expiry);
    tokens.put(secret, token);
    return token;
  }

  private Token addScore(String secret, long gameId, Instant expiry) {
    Token token = new Token(200 + gameId, Type.ADD_SCORE, null, secret, "{\"game-id\": " + gameId + "}", PAST, PAST,
        expiry);
    tokens.put(secret, token);
    return token;
  }

  private static Request request(Map<String, String> headers) {
    return RequestPoliciesTest.request("GET", "/api/games", headers);
  }

  private Caller authenticate(Map<String, String> headers) {
    return authenticator.authenticate(request(headers));
  }

  private static ApiException failure(Runnable action) {
    return assertThrows(ApiException.class, action::run);
  }

  private static void assertStatus(int status, String code, ApiException error) {
    assertEquals(status, error.status());
    assertEquals(code, error.code());
  }

  @Test
  void aRequestWithoutCredentialsIsAnAnonymousPublicCaller() {
    Caller caller = authenticate(Map.of());

    assertFalse(caller.isRegistered());
    assertFalse(caller.hasAddScoreToken());
    assertFalse(caller.isAdmin());
  }

  @Test
  void aBasicAuthorizationHeaderIsLeftToItsRoute() {
    assertFalse(authenticate(Map.of("Authorization", "Basic YTpi")).isRegistered());
  }

  @Test
  void aValidSessionTokenMakesARegisteredCaller() {
    user(3, "owner");
    session("s3cret", 3, FUTURE);

    Caller caller = authenticate(Map.of("Authorization", "Bearer s3cret"));

    assertTrue(caller.isRegistered());
    assertEquals(3L, caller.userId());
    assertFalse(caller.isAdmin());
    assertFalse(caller.hasAddScoreToken());
  }

  @Test
  void aSessionTokenWithoutExpiryNeverExpires() {
    user(3, "owner");
    session("s3cret", 3, null);

    assertTrue(authenticate(Map.of("Authorization", "Bearer s3cret")).isRegistered());
  }

  @Test
  void theAdminRealmMakesAnAdminCaller() {
    user(1, "owner", "admin");
    session("admin-secret", 1, FUTURE);

    assertTrue(authenticate(Map.of("Authorization", "Bearer admin-secret")).isAdmin());
  }

  @Test
  void anExpiredSessionTokenIsTreatedAsMissing() {
    user(3, "owner");
    session("old", 3, PAST);

    assertStatus(401, "unauthorized", failure(() -> authenticate(Map.of("Authorization", "Bearer old"))));
  }

  @Test
  void aTokenThatExpiresExactlyNowIsExpired() {
    user(3, "owner");
    session("edge", 3, NOW);

    assertStatus(401, "unauthorized", failure(() -> authenticate(Map.of("Authorization", "Bearer edge"))));
  }

  @Test
  void anUnknownBearerTokenIsUnauthorized() {
    assertStatus(401, "unauthorized", failure(() -> authenticate(Map.of("Authorization", "Bearer nope"))));
  }

  @Test
  void anEmptyBearerValueIsUnauthorized() {
    assertStatus(401, "unauthorized", failure(() -> authenticate(Map.of("Authorization", "Bearer "))));
    assertStatus(401, "unauthorized", failure(() -> authenticate(Map.of("Authorization", "Bearer"))));
  }

  @Test
  void aSessionTokenWhoseUserIsGoneIsUnauthorized() {
    session("orphan", 9, FUTURE);

    assertStatus(401, "unauthorized", failure(() -> authenticate(Map.of("Authorization", "Bearer orphan"))));
  }

  @Test
  void aOneTimeCodeIsNotACredential() {
    user(3, "owner");
    tokens.put("code", new Token(5, Type.ONE_TIME_CODE, 3L, null, "code", PAST, PAST, FUTURE));
    tokens.put("by-secret", new Token(6, Type.ONE_TIME_CODE, 3L, "by-secret", "x", PAST, PAST, FUTURE));

    assertStatus(401, "unauthorized", failure(() -> authenticate(Map.of("Authorization", "Bearer by-secret"))));
  }

  @Test
  void anAddScoreBearerTokenMakesATokenCallerForItsGame() {
    addScore("share", 7, null);

    Caller caller = authenticate(Map.of("Authorization", "Bearer share"));

    assertFalse(caller.isRegistered());
    assertTrue(caller.hasAddScoreToken());
    assertEquals(7L, caller.addScoreGameId());
  }

  @Test
  void theAddScoreHeaderMakesATokenCaller() {
    addScore("share", 7, FUTURE);

    Caller caller = authenticate(Map.of("X-Add-Score-Token", "share"));

    assertFalse(caller.isRegistered());
    assertEquals(7L, caller.addScoreGameId());
  }

  @Test
  void aSignedInUserCanAlsoPresentAnAddScoreToken() {
    user(3, "owner");
    session("s3cret", 3, FUTURE);
    addScore("share", 7, null);

    Caller caller = authenticate(Map.of("Authorization", "Bearer s3cret", "X-Add-Score-Token", "share"));

    assertEquals(3L, caller.userId());
    assertEquals(7L, caller.addScoreGameId());
  }

  @Test
  void anExpiredOrUnknownAddScoreHeaderIsUnauthorized() {
    addScore("old", 7, PAST);

    assertStatus(401, "unauthorized", failure(() -> authenticate(Map.of("X-Add-Score-Token", "old"))));
    assertStatus(401, "unauthorized", failure(() -> authenticate(Map.of("X-Add-Score-Token", "nope"))));
  }

  @Test
  void aSessionTokenInTheAddScoreHeaderIsUnauthorized() {
    user(3, "owner");
    session("s3cret", 3, FUTURE);

    assertStatus(401, "unauthorized", failure(() -> authenticate(Map.of("X-Add-Score-Token", "s3cret"))));
  }

  @Test
  void requireRegisteredNeedsASession() {
    Caller anonymous = Caller.ANONYMOUS;
    user(3, "owner");
    session("s3cret", 3, FUTURE);
    Caller registered = authenticate(Map.of("Authorization", "Bearer s3cret"));

    assertStatus(401, "unauthorized", failure(() -> Authenticator.requireRegistered(anonymous)));
    assertDoesNotThrow(() -> Authenticator.requireRegistered(registered));
  }

  @Test
  void anAddScoreTokenAloneIsNotRegistered() {
    addScore("share", 7, null);
    Caller caller = authenticate(Map.of("Authorization", "Bearer share"));

    assertStatus(401, "unauthorized", failure(() -> Authenticator.requireRegistered(caller)));
  }

  @Test
  void requireAdminSeparatesMissingCredentialsFromMissingRole() {
    user(3, "owner");
    session("plain", 3, FUTURE);
    user(1, "owner", "admin");
    session("admin", 1, FUTURE);

    assertStatus(401, "unauthorized", failure(() -> Authenticator.requireAdmin(Caller.ANONYMOUS)));
    assertStatus(403, "forbidden",
        failure(() -> Authenticator.requireAdmin(authenticate(Map.of("Authorization", "Bearer plain")))));
    assertDoesNotThrow(() -> Authenticator.requireAdmin(authenticate(Map.of("Authorization", "Bearer admin"))));
  }

  @Test
  void requireSelfAcceptsOnlyTheAddressedUser() {
    user(3, "owner");
    session("s3cret", 3, FUTURE);
    Caller caller = authenticate(Map.of("Authorization", "Bearer s3cret"));

    assertDoesNotThrow(() -> Authenticator.requireSelf(caller, 3));
    assertStatus(403, "forbidden", failure(() -> Authenticator.requireSelf(caller, 4)));
    assertStatus(401, "unauthorized", failure(() -> Authenticator.requireSelf(Caller.ANONYMOUS, 3)));
  }

  @Test
  void requireSelfOrAdminAlsoAcceptsAnAdmin() {
    user(1, "owner", "admin");
    session("admin", 1, FUTURE);
    user(3, "owner");
    session("s3cret", 3, FUTURE);
    Caller admin = authenticate(Map.of("Authorization", "Bearer admin"));
    Caller plain = authenticate(Map.of("Authorization", "Bearer s3cret"));

    assertDoesNotThrow(() -> Authenticator.requireSelfOrAdmin(admin, 3));
    assertDoesNotThrow(() -> Authenticator.requireSelfOrAdmin(plain, 3));
    assertStatus(403, "forbidden", failure(() -> Authenticator.requireSelfOrAdmin(plain, 1)));
    assertStatus(401, "unauthorized", failure(() -> Authenticator.requireSelfOrAdmin(Caller.ANONYMOUS, 3)));
  }

  @Test
  void requireOwnerAcceptsOnlyTheOwnerOfTheGame() {
    user(3, "owner");
    session("s3cret", 3, FUTURE);
    Caller caller = authenticate(Map.of("Authorization", "Bearer s3cret"));

    assertDoesNotThrow(() -> Authenticator.requireOwner(caller, 3));
    assertStatus(403, "forbidden", failure(() -> Authenticator.requireOwner(caller, 5)));
    assertStatus(401, "unauthorized", failure(() -> Authenticator.requireOwner(Caller.ANONYMOUS, 3)));
  }

  @Test
  void requireOwnerOrAdminAlsoAcceptsAnAdmin() {
    user(1, "owner", "admin");
    session("admin", 1, FUTURE);
    user(3, "owner");
    session("s3cret", 3, FUTURE);
    Caller admin = authenticate(Map.of("Authorization", "Bearer admin"));
    Caller plain = authenticate(Map.of("Authorization", "Bearer s3cret"));

    assertDoesNotThrow(() -> Authenticator.requireOwnerOrAdmin(admin, 5));
    assertDoesNotThrow(() -> Authenticator.requireOwnerOrAdmin(plain, 3));
    assertStatus(403, "forbidden", failure(() -> Authenticator.requireOwnerOrAdmin(plain, 5)));
  }

  @Test
  void requireAddScoreTokenChecksTheGameOfTheToken() {
    addScore("share", 7, null);
    Caller caller = authenticate(Map.of("X-Add-Score-Token", "share"));

    assertDoesNotThrow(() -> Authenticator.requireAddScoreToken(caller, 7));
    assertStatus(403, "forbidden", failure(() -> Authenticator.requireAddScoreToken(caller, 8)));
    assertStatus(401, "unauthorized", failure(() -> Authenticator.requireAddScoreToken(Caller.ANONYMOUS, 7)));
  }

  @Test
  void meResolvesToTheCallerInAUserPlaceholder() {
    user(3, "owner");
    session("s3cret", 3, FUTURE);
    Caller caller = authenticate(Map.of("Authorization", "Bearer s3cret"));
    ApiRequest request = new ApiRequest(ApiRouterTest.request("GET", "/api/users/me", null, null),
        Map.of("user-id", "me"), caller);

    assertEquals(3L, request.userId("user-id"));
    assertSame(caller, request.caller());
  }

  @Test
  void meWithoutASessionIsUnauthorized() {
    ApiRequest request = new ApiRequest(ApiRouterTest.request("GET", "/api/users/me", null, null),
        Map.of("user-id", "me"), Caller.ANONYMOUS);

    assertStatus(401, "unauthorized", failure(() -> request.userId("user-id")));
  }

  @Test
  void aNumericUserPlaceholderIsAnIdentifierAndMalformedOnesAreRejected() {
    ApiRequest numeric = new ApiRequest(ApiRouterTest.request("GET", "/api/users/12", null, null),
        Map.of("user-id", "12"), Caller.ANONYMOUS);
    ApiRequest malformed = new ApiRequest(ApiRouterTest.request("GET", "/api/users/ME", null, null),
        Map.of("user-id", "ME"), Caller.ANONYMOUS);

    assertEquals(12L, numeric.userId("user-id"));
    assertStatus(400, "invalid-identifier", failure(() -> malformed.userId("user-id")));
  }

  @Test
  void theRouterAuthenticatesEachRequestAndPassesTheCallerToTheRoute() throws Exception {
    user(3, "owner");
    session("s3cret", 3, FUTURE);
    ApiRouter router = new ApiRouter(authenticator);
    long[] seen = {0};
    router.register("GET", "/api/users/{{user-id}}", "Get a user", List.of("owner"), (request, response) -> {
      seen[0] = request.userId("user-id");
      ApiRouter.writeJson(response, 200, new com.google.gson.JsonObject());
    });
    ApiRouterTest.RecordedResponse recorded = new ApiRouterTest.RecordedResponse();

    router.dispatch(RequestPoliciesTest.request("GET", "/api/users/me", Map.of("Authorization", "Bearer s3cret")),
        ApiRouterTest.response(recorded));

    assertEquals(200, recorded.status);
    assertEquals(3L, seen[0]);
  }

  @Test
  void theRouterAnswers401WithoutCallingTheRouteWhenCredentialsAreInvalid() throws Exception {
    ApiRouter router = new ApiRouter(authenticator);
    boolean[] called = {false};
    router.register("GET", "/api/games", "List games", List.of(), (request, response) -> called[0] = true);
    ApiRouterTest.RecordedResponse recorded = new ApiRouterTest.RecordedResponse();

    router.dispatch(RequestPoliciesTest.request("GET", "/api/games", Map.of("Authorization", "Bearer nope")),
        ApiRouterTest.response(recorded));

    assertEquals(401, recorded.status);
    assertFalse(called[0]);
    assertEquals("unauthorized", recorded.json().get("code").getAsString());
    assertNull(recorded.headers.get("Allow"));
  }
}
