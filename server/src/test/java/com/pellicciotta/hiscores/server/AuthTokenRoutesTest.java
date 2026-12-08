package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pellicciotta.hiscores.server.AuthGateway.Identity;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.TokenRepository.Type;
import com.pellicciotta.hiscores.server.UserRepository.User;
import com.pellicciotta.support.http.Cookie;
import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthTokenRoutesTest {
  /** A clock that tests move forward. */
  static final class MutableClock extends Clock {
    private Instant now;

    MutableClock(Instant now) {
      this.now = now;
    }

    void advance(Duration duration) {
      now = now.plus(duration);
    }

    @Override
    public java.time.ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(java.time.ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }

  /** Users and tokens in memory, with the expiry rules of the database repositories. */
  static final class InMemoryStore implements AuthTokenRoutes.Store {
    private final Clock clock;
    private final List<User> users = new ArrayList<>();
    private final List<Token> tokens = new ArrayList<>();
    private long nextId = 1;
    private int secretCounter;

    InMemoryStore(Clock clock) {
      this.clock = clock;
    }

    List<User> users() {
      return users;
    }

    List<Token> tokens() {
      return tokens;
    }

    @Override
    public Optional<User> findUserByAuthUserId(long authUserId) {
      return users.stream().filter(user -> user.authUserId() != null && user.authUserId() == authUserId).findFirst();
    }

    @Override
    public Optional<User> findUserByEmail(String email) {
      return users.stream().filter(user -> user.email().equals(email)).findFirst();
    }

    @Override
    public Optional<User> findUserById(long id) {
      return users.stream().filter(user -> user.id() == id).findFirst();
    }

    @Override
    public User createUser(Long authUserId, String name, String email, List<String> realms, String timezone) {
      ensureEmailFree(-1, email);
      Instant now = clock.instant();
      User user = new User(nextId++, authUserId, name, email, List.copyOf(realms), timezone, now, now, null);
      users.add(user);
      return user;
    }

    @Override
    public User updateProfile(long id, String name, String email) {
      ensureEmailFree(id, email);
      User old = findUserById(id).orElseThrow();
      return replace(new User(id, old.authUserId(), name, email, old.realms(), old.timezone(), old.creationTime(),
          clock.instant(), old.deletionTime()));
    }

    @Override
    public User addRealm(long id, String realm) {
      User old = findUserById(id).orElseThrow();
      List<String> realms = new ArrayList<>(old.realms());
      if (!realms.contains(realm)) {
        realms.add(realm);
      }
      return replace(new User(id, old.authUserId(), old.name(), old.email(), realms, old.timezone(),
          old.creationTime(), old.lastActivityTime(), old.deletionTime()));
    }

    @Override
    public Token createOneTimeCode(long userId, Instant expiryTime) {
      return add(Type.ONE_TIME_CODE, userId, null, String.format("code%04d", secretCounter++), expiryTime);
    }

    @Override
    public boolean consumeOneTimeCode(long userId, String code) {
      Instant now = clock.instant();
      return tokens.removeIf(token -> token.type() == Type.ONE_TIME_CODE && token.userId() == userId
          && token.data().equals(code) && !token.isExpiredAt(now));
    }

    @Override
    public Token createSession(long userId, Instant expiryTime) {
      return add(Type.SESSION, userId, "secret-" + (secretCounter++), null, expiryTime);
    }

    @Override
    public Optional<Token> findActiveBySecret(String secret) {
      Instant now = clock.instant();
      return tokens.stream().filter(token -> secret.equals(token.secret()) && !token.isExpiredAt(now)).findFirst();
    }

    @Override
    public boolean revoke(long id) {
      return tokens.removeIf(token -> token.id() == id);
    }

    @Override
    public long countActiveSessions() {
      Instant now = clock.instant();
      return tokens.stream().filter(token -> token.type() == Type.SESSION && !token.isExpiredAt(now)).count();
    }

    private Token add(Type type, long userId, String secret, String data, Instant expiryTime) {
      Instant now = clock.instant();
      Token token = new Token(nextId++, type, userId, secret, data, now, now, expiryTime);
      tokens.add(token);
      return token;
    }

    private User replace(User user) {
      users.replaceAll(existing -> existing.id() == user.id() ? user : existing);
      return user;
    }

    private void ensureEmailFree(long exceptId, String email) {
      for (User user : users) {
        if (user.id() != exceptId && user.email().equals(email)) {
          throw new UserRepository.DuplicateUserException(new java.sql.SQLException("duplicate"));
        }
      }
    }
  }

  /** A gateway that knows a fixed set of authorization codes. */
  static final class FakeGateway implements AuthGateway {
    final Map<String, Identity> identities = new HashMap<>();

    @Override
    public Identity validate(String authorizationCode) {
      Identity identity = identities.get(authorizationCode);
      if (identity == null) {
        throw new SignInRejectedException("Auth did not accept the code");
      }
      return identity;
    }
  }

  /** What a route wrote. */
  static final class Answer {
    int status = 200;
    final Map<String, String> headers = new HashMap<>();
    final List<Cookie> cookies = new ArrayList<>();
    final ByteArrayOutputStream body = new ByteArrayOutputStream();

    JsonObject json() {
      return JsonParser.parseString(body.toString(StandardCharsets.UTF_8)).getAsJsonObject();
    }

    Cookie cookie(String name) {
      return cookies.stream().filter(cookie -> cookie.getName().equals(name)).findFirst().orElse(null);
    }
  }

  private static final Instant START = Instant.parse("2026-12-01T10:00:00Z");

  private MutableClock clock;
  private InMemoryStore store;
  private FakeGateway gateway;
  private ApiRouter router;

  @BeforeEach
  void setUp() {
    clock = new MutableClock(START);
    store = new InMemoryStore(clock);
    gateway = new FakeGateway();
    gateway.identities.put("code-hilde", new Identity(912, "Hilde Jansen", "hilde@example.com", false));
    gateway.identities.put("code-admin", new Identity(912, "Hilde Jansen", "hilde@example.com", true));
    gateway.identities.put("code-renamed", new Identity(912, "Hilde J.", "hilde.j@example.com", false));
    gateway.identities.put("code-other", new Identity(77, "Otto", "otto@example.com", false));
    gateway.identities.put("code-clash", new Identity(78, "Imposter", "hilde@example.com", false));
    Authenticator authenticator = new Authenticator(secret -> store.findActiveBySecret(secret).orElse(null),
        id -> store.findUserById(id).orElse(null), clock);
    router = new ApiRouter(authenticator);
    new AuthTokenRoutes(gateway, store, clock).register(router);
  }

  private Answer call(String method, String path, String query, Map<String, String> headers) {
    Map<String, String> sent = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    sent.putAll(headers);
    Request request = (Request) Proxy.newProxyInstance(Request.class.getClassLoader(), new Class<?>[] {Request.class},
        (proxy, call, args) -> switch (call.getName()) {
          case "getMethod" -> method;
          case "getRequestURI" -> path;
          case "getQueryString" -> query;
          case "getHeader" -> sent.get((String) args[0]);
          case "getInputStream" -> (InputStream) new ByteArrayInputStream(new byte[0]);
          default -> throw new UnsupportedOperationException(call.getName());
        });
    Answer answer = new Answer();
    Response response = (Response) Proxy.newProxyInstance(Response.class.getClassLoader(),
        new Class<?>[] {Response.class}, (proxy, call, args) -> {
          switch (call.getName()) {
            case "setStatus" -> answer.status = (Integer) args[0];
            case "setHeader" -> answer.headers.put((String) args[0], (String) args[1]);
            case "setContentLength" -> { }
            case "addCookie" -> answer.cookies.add((Cookie) args[0]);
            case "getOutputStream" -> {
              return (OutputStream) answer.body;
            }
            default -> throw new UnsupportedOperationException(call.getName());
          }
          return null;
        });
    assertTrue(router.dispatch(request, response));
    return answer;
  }

  private Answer callback(String code) {
    return call("GET", "/api/auth-token/callback", code == null ? null : "authorization-code=" + code, Map.of());
  }

  private static Map<String, String> basic(String email, String passcode) {
    String credentials = email + ":" + passcode;
    return Map.of("Authorization",
        "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8)));
  }

  private static Map<String, String> bearer(String token) {
    return Map.of("Authorization", "Bearer " + token);
  }

  private Answer signIn(String code) {
    JsonObject passcode = callback(code).json();
    return call("POST", "/api/auth-token", null,
        basic(passcode.get("email").getAsString(), passcode.get("one-time-passcode").getAsString()));
  }

  @Test
  void firstSignInCreatesTheUserAndReturnsAOneTimePasscode() {
    Answer answer = callback("code-hilde");

    assertEquals(200, answer.status);
    JsonObject body = answer.json();
    assertEquals("hilde@example.com", body.get("email").getAsString());
    assertEquals(8, body.get("one-time-passcode").getAsString().length());
    assertEquals(1, store.users().size());
    User user = store.users().get(0);
    assertEquals("Hilde Jansen", user.name());
    assertEquals(Long.valueOf(912), user.authUserId());
    assertEquals(List.of("owner"), user.realms());
    assertEquals("UTC", user.timezone());
  }

  @Test
  void passcodeExpiresFiveMinutesAfterTheCallback() {
    callback("code-hilde");

    Token code = store.tokens().get(0);
    assertEquals(Type.ONE_TIME_CODE, code.type());
    assertEquals(START.plus(Duration.ofMinutes(5)), code.expiryTime());
  }

  @Test
  void firstSignInOfAnAdministratorHoldsBothRealms() {
    callback("code-admin");

    assertEquals(List.of("owner", "admin"), store.users().get(0).realms());
  }

  @Test
  void repeatSignInUpdatesNameAndEmailWithoutCreatingAnotherUser() {
    callback("code-hilde");

    Answer answer = callback("code-renamed");

    assertEquals(200, answer.status);
    assertEquals("hilde.j@example.com", answer.json().get("email").getAsString());
    assertEquals(1, store.users().size());
    assertEquals("Hilde J.", store.users().get(0).name());
    assertEquals("hilde.j@example.com", store.users().get(0).email());
  }

  @Test
  void repeatSignInAddsTheAdminRealmButNeverRemovesIt() {
    callback("code-hilde");
    assertEquals(List.of("owner"), store.users().get(0).realms());

    callback("code-admin");
    assertEquals(List.of("owner", "admin"), store.users().get(0).realms());

    callback("code-hilde");
    assertEquals(List.of("owner", "admin"), store.users().get(0).realms());
  }

  @Test
  void aUserMarkedForDeletionCanStillSignIn() {
    callback("code-hilde");
    User user = store.users().get(0);
    store.users().set(0, new User(user.id(), user.authUserId(), user.name(), user.email(), user.realms(),
        user.timezone(), user.creationTime(), user.lastActivityTime(), START));

    assertEquals(200, callback("code-hilde").status);
    assertEquals(START, store.users().get(0).deletionTime());
  }

  @Test
  void callbackWithoutACodeAnswersMissingAuthorizationCode() {
    Answer answer = callback(null);

    assertEquals(400, answer.status);
    assertEquals("missing-authorization-code", answer.json().get("code").getAsString());
    assertTrue(store.users().isEmpty());
  }

  @Test
  void callbackWithACodeThatAuthRejectsAnswersSignInFailed() {
    Answer answer = callback("code-unknown");

    assertEquals(403, answer.status);
    assertEquals("sign-in-failed", answer.json().get("code").getAsString());
    assertTrue(store.users().isEmpty());
  }

  @Test
  void callbackFailsWhenAnotherAccountHoldsTheEmailAddress() {
    callback("code-other");
    callback("code-hilde");

    Answer answer = callback("code-clash");

    assertEquals(403, answer.status);
    assertEquals("sign-in-failed", answer.json().get("code").getAsString());
    assertEquals(2, store.users().size());
  }

  @Test
  void exchangingThePasscodeOpensA30DaySessionAndSetsTheRememberMeCookie() {
    Answer answer = signIn("code-hilde");

    assertEquals(200, answer.status);
    JsonObject body = answer.json();
    User user = store.users().get(0);
    assertEquals(user.id(), body.get("user-id").getAsLong());
    assertEquals("hilde@example.com", body.get("email").getAsString());
    assertEquals("2026-12-31T10:00:00Z", body.get("expiration-time").getAsString());
    String bearer = body.get("bearer-token").getAsString();
    Token session = store.findActiveBySecret(bearer).orElseThrow();
    assertEquals(Type.SESSION, session.type());
    assertEquals(body.get("id").getAsLong(), session.id());
    Cookie cookie = answer.cookie("remember-me");
    assertNotNull(cookie);
    assertEquals(bearer, cookie.getValue());
    assertEquals(30 * 24 * 60 * 60, cookie.getMaxAge());
    assertEquals("/", cookie.getPath());
  }

  @Test
  void aPasscodeWorksOnce() {
    JsonObject passcode = callback("code-hilde").json();
    Map<String, String> credentials = basic("hilde@example.com", passcode.get("one-time-passcode").getAsString());

    assertEquals(200, call("POST", "/api/auth-token", null, credentials).status);
    Answer second = call("POST", "/api/auth-token", null, credentials);

    assertEquals(401, second.status);
    assertEquals("invalid-passcode", second.json().get("code").getAsString());
    assertNull(second.cookie("remember-me"));
  }

  @Test
  void aPasscodeExpiresAfterFiveMinutes() {
    JsonObject passcode = callback("code-hilde").json();
    clock.advance(Duration.ofMinutes(5));

    Answer answer = call("POST", "/api/auth-token", null,
        basic("hilde@example.com", passcode.get("one-time-passcode").getAsString()));

    assertEquals(401, answer.status);
    assertEquals("invalid-passcode", answer.json().get("code").getAsString());
  }

  @Test
  void aPasscodeStillWorksJustBeforeItExpires() {
    JsonObject passcode = callback("code-hilde").json();
    clock.advance(Duration.ofMinutes(5).minusSeconds(1));

    assertEquals(200, call("POST", "/api/auth-token", null,
        basic("hilde@example.com", passcode.get("one-time-passcode").getAsString())).status);
  }

  @Test
  void aWrongPasscodeAnEmailThatIsNotRegisteredAndMissingCredentialsAreAllInvalid() {
    callback("code-hilde");

    assertEquals("invalid-passcode",
        call("POST", "/api/auth-token", null, basic("hilde@example.com", "nope")).json().get("code").getAsString());
    assertEquals("invalid-passcode",
        call("POST", "/api/auth-token", null, basic("nobody@example.com", "nope")).json().get("code").getAsString());
    assertEquals("invalid-passcode",
        call("POST", "/api/auth-token", null, Map.of()).json().get("code").getAsString());
    assertEquals("invalid-passcode", call("POST", "/api/auth-token", null,
        Map.of("Authorization", "Basic !!!not-base64")).json().get("code").getAsString());
    assertEquals(401, call("POST", "/api/auth-token", null, Map.of()).status);
  }

  @Test
  void aPasscodeOfAnotherUserDoesNotWork() {
    JsonObject passcode = callback("code-hilde").json();
    callback("code-other");

    Answer answer = call("POST", "/api/auth-token", null,
        basic("otto@example.com", passcode.get("one-time-passcode").getAsString()));

    assertEquals(401, answer.status);
  }

  @Test
  void aValidBearerSessionInsteadOfBasicCredentialsGetsThatSessionBack() {
    JsonObject first = signIn("code-hilde").json();

    Answer again = call("POST", "/api/auth-token", null, bearer(first.get("bearer-token").getAsString()));

    assertEquals(200, again.status);
    assertEquals(first.get("id").getAsLong(), again.json().get("id").getAsLong());
    assertEquals(first.get("bearer-token").getAsString(), again.json().get("bearer-token").getAsString());
    assertEquals(first.get("expiration-time").getAsString(), again.json().get("expiration-time").getAsString());
    assertEquals(first.get("bearer-token").getAsString(), again.cookie("remember-me").getValue());
    assertEquals(1, store.tokens().stream().filter(token -> token.type() == Type.SESSION).count());
  }

  @Test
  void anExpiredBearerSessionAnswersUnauthorized() {
    JsonObject first = signIn("code-hilde").json();
    clock.advance(Duration.ofDays(30));

    Answer answer = call("POST", "/api/auth-token", null, bearer(first.get("bearer-token").getAsString()));

    assertEquals(401, answer.status);
    assertEquals("unauthorized", answer.json().get("code").getAsString());
  }

  @Test
  void signingOutRevokesTheSessionAndClearsTheCookie() {
    String bearer = signIn("code-hilde").json().get("bearer-token").getAsString();

    Answer out = call("DELETE", "/api/auth-token", null, bearer(bearer));

    assertEquals(204, out.status);
    assertEquals(0, out.body.size());
    Cookie cookie = out.cookie("remember-me");
    assertNotNull(cookie);
    assertEquals(0, cookie.getMaxAge());
    assertEquals("/", cookie.getPath());
    assertTrue(store.findActiveBySecret(bearer).isEmpty());
    Answer reuse = call("DELETE", "/api/auth-token", null, bearer(bearer));
    assertEquals(401, reuse.status);
    assertEquals("unauthorized", reuse.json().get("code").getAsString());
  }

  @Test
  void signingOutKeepsTheOtherSessionsOfTheUser() {
    String first = signIn("code-hilde").json().get("bearer-token").getAsString();
    String second = signIn("code-hilde").json().get("bearer-token").getAsString();
    assertNotEquals(first, second);

    call("DELETE", "/api/auth-token", null, bearer(first));

    assertTrue(store.findActiveBySecret(first).isEmpty());
    assertFalse(store.findActiveBySecret(second).isEmpty());
  }

  @Test
  void signingOutWithoutASessionAnswersUnauthorized() {
    assertEquals(401, call("DELETE", "/api/auth-token", null, Map.of()).status);
    assertEquals("unauthorized",
        call("DELETE", "/api/auth-token", null, Map.of()).json().get("code").getAsString());
  }

  @Test
  void theRoutesAreListedAsPublicExceptSignOut() {
    var routes = new ApiRouter();
    new AuthTokenRoutes(gateway, store, clock).register(routes);

    List<String> described = new ArrayList<>();
    routes.describe().forEach(element -> {
      JsonObject route = element.getAsJsonObject();
      described.add(route.get("method").getAsString() + " " + route.get("uri-pattern").getAsString() + " "
          + route.getAsJsonArray("realms").size());
    });
    assertEquals(List.of("DELETE /api/auth-token 1", "POST /api/auth-token 0", "GET /api/auth-token/callback 0"),
        described);
  }
}
