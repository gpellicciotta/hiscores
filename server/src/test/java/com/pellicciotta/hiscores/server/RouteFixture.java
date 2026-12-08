package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pellicciotta.hiscores.server.AuthTokenRoutesTest.MutableClock;
import com.pellicciotta.hiscores.server.TokenRepository.Listing;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.TokenRepository.Type;
import com.pellicciotta.hiscores.server.UserRepository.User;
import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.ToLongFunction;

/** Users, tokens, and a router in memory, with the behavior of the database repositories the routes rely on. */
final class RouteFixture implements UserRoutes.Store, TokenAdminRoutes.Store {
  /** What a route wrote. */
  static final class Answer {
    int status = 200;
    final Map<String, String> headers = new HashMap<>();
    final ByteArrayOutputStream body = new ByteArrayOutputStream();

    JsonElement parsed() {
      return JsonParser.parseString(body.toString(StandardCharsets.UTF_8));
    }

    JsonObject json() {
      return parsed().getAsJsonObject();
    }

    JsonArray array() {
      return parsed().getAsJsonArray();
    }
  }

  static final Instant START = Instant.parse("2026-12-01T10:00:00Z");

  final MutableClock clock = new MutableClock(START);
  final List<User> users = new ArrayList<>();
  final List<Token> tokens = new ArrayList<>();
  final Map<Long, String> gameNames = new HashMap<>();
  final List<Long> permanentlyDeleted = new ArrayList<>();
  final ApiRouter router;
  private long nextUserId = 1;
  private long nextTokenId = 1;
  private int secretCounter;

  RouteFixture() {
    Authenticator authenticator = new Authenticator(secret -> findActiveBySecret(secret).orElse(null),
        id -> findById(id).orElse(null), clock);
    router = new ApiRouter(authenticator);
    new UserRoutes(this, clock).register(router);
    new TokenAdminRoutes(this, clock).register(router);
  }

  User addUser(String name, String email, boolean admin) {
    List<String> realms = admin ? List.of("owner", "admin") : List.of("owner");
    User user = new User(nextUserId++, 900 + nextUserId, name, email, realms, "UTC", START, START, null);
    users.add(user);
    return user;
  }

  Token addSession(User user, Duration lifetime) {
    return addToken(Type.SESSION, user.id(), "session-secret-" + secretCounter++, null, START.plus(lifetime));
  }

  Token addOneTimeCode(User user) {
    return addToken(Type.ONE_TIME_CODE, user.id(), null, "code" + secretCounter++, START.plus(Duration.ofMinutes(5)));
  }

  Token addAddScore(long gameId, String gameName) {
    return addAddScore(gameId, gameName, null);
  }

  Token addAddScore(long gameId, String gameName, Instant expiryTime) {
    gameNames.put(gameId, gameName);
    return addToken(Type.ADD_SCORE, null, "add-score-secret-" + secretCounter++, "{\"game-id\": " + gameId + "}",
        expiryTime);
  }

  private Token addToken(Type type, Long userId, String secret, String data, Instant expiryTime) {
    Token token = new Token(nextTokenId++, type, userId, secret, data, clock.instant(), clock.instant(), expiryTime);
    tokens.add(token);
    return token;
  }

  User user(long id) {
    return findById(id).orElseThrow();
  }

  List<Token> sessionsOf(User user) {
    return tokens.stream().filter(token -> token.type() == Type.SESSION && token.userId() == user.id()).toList();
  }

  // --- UserRoutes.Store ---

  @Override
  public Optional<User> findById(long id) {
    return users.stream().filter(user -> user.id() == id).findFirst();
  }

  @Override
  public List<User> pageUsers(Paging.Fetch fetch) {
    return select(users, User::id, fetch);
  }

  @Override
  public User updateAccount(long id, String name, String email, String timezone) {
    for (User other : users) {
      if (other.id() != id && other.email().equals(email)) {
        throw new UserRepository.DuplicateUserException(new SQLException("duplicate"));
      }
    }
    User old = user(id);
    return replace(new User(id, old.authUserId(), name == null ? old.name() : name, email == null ? old.email() : email,
        old.realms(), timezone == null ? old.timezone() : timezone, old.creationTime(), clock.instant(),
        old.deletionTime()));
  }

  @Override
  public boolean markForDeletion(long id, Instant time) {
    User old = user(id);
    if (old.deletionTime() != null) {
      return false;
    }
    replace(new User(id, old.authUserId(), old.name(), old.email(), old.realms(), old.timezone(), old.creationTime(),
        clock.instant(), time));
    return true;
  }

  @Override
  public boolean undoDeletion(long id) {
    User old = user(id);
    if (old.deletionTime() == null) {
      return false;
    }
    replace(new User(id, old.authUserId(), old.name(), old.email(), old.realms(), old.timezone(), old.creationTime(),
        clock.instant(), null));
    return true;
  }

  @Override
  public int revokeSessionsExcept(long userId, long keepTokenId) {
    int before = tokens.size();
    tokens.removeIf(token -> token.type() == Type.SESSION && token.userId() == userId && token.id() != keepTokenId);
    return before - tokens.size();
  }

  @Override
  public boolean deletePermanently(long id) {
    permanentlyDeleted.add(id);
    tokens.removeIf(token -> token.userId() != null && token.userId() == id);
    return users.removeIf(user -> user.id() == id);
  }

  // --- TokenAdminRoutes.Store ---

  @Override
  public Optional<Token> findActiveBySecret(String secret) {
    Instant now = clock.instant();
    return tokens.stream()
        .filter(token -> token.type() != Type.ONE_TIME_CODE && secret.equals(token.secret()) && !token.isExpiredAt(now))
        .findFirst();
  }

  @Override
  public List<Listing> pageTokens(Paging.Fetch fetch) {
    List<Token> listed = tokens.stream().filter(token -> token.type() != Type.ONE_TIME_CODE).toList();
    List<Listing> listings = new ArrayList<>();
    for (Token token : select(listed, Token::id, fetch)) {
      User owner = token.userId() == null ? null : findById(token.userId()).orElse(null);
      Long gameId = token.type() == Type.ADD_SCORE ? Long.valueOf(token.gameId()) : null;
      listings.add(new Listing(new Token(token.id(), token.type(), token.userId(), null, token.data(),
          token.creationTime(), token.lastActivityTime(), token.expiryTime()), owner == null ? null : owner.email(),
          owner == null ? null : owner.name(), gameId, gameId == null ? null : gameNames.get(gameId)));
    }
    return listings;
  }

  @Override
  public boolean revokeToken(long id) {
    return tokens.removeIf(token -> token.id() == id && token.type() != Type.ONE_TIME_CODE);
  }

  private User replace(User user) {
    users.replaceAll(existing -> existing.id() == user.id() ? user : existing);
    return user;
  }

  /** Applies the key range, the order, and the limit of a fetch to rows in memory, as the SQL of a repository does. */
  static <T> List<T> select(List<T> rows, ToLongFunction<T> id, Paging.Fetch fetch) {
    Comparator<T> order = Comparator.comparingLong(id);
    return rows.stream()
        .filter(row -> fetch.after() == null || id.applyAsLong(row) > fetch.after())
        .filter(row -> fetch.before() == null || id.applyAsLong(row) < fetch.before())
        .sorted(fetch.descending() ? order.reversed() : order)
        .limit(fetch.limit())
        .toList();
  }

  static Map<String, String> bearer(Token token) {
    return Map.of("Authorization", "Bearer " + token.secret());
  }

  Answer call(String method, String path, String query, Map<String, String> headers, String body) {
    Map<String, String> sent = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    sent.putAll(headers);
    byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
    Request request = (Request) Proxy.newProxyInstance(Request.class.getClassLoader(), new Class<?>[] {Request.class},
        (proxy, call, args) -> switch (call.getName()) {
          case "getMethod" -> method;
          case "getRequestURI" -> path;
          case "getQueryString" -> query;
          case "getHeader" -> sent.get((String) args[0]);
          case "getInputStream" -> (InputStream) new ByteArrayInputStream(bytes);
          default -> throw new UnsupportedOperationException(call.getName());
        });
    Answer answer = new Answer();
    Response response = (Response) Proxy.newProxyInstance(Response.class.getClassLoader(),
        new Class<?>[] {Response.class}, (proxy, call, args) -> {
          switch (call.getName()) {
            case "setStatus" -> answer.status = (Integer) args[0];
            case "setHeader" -> answer.headers.put((String) args[0], (String) args[1]);
            case "setContentLength" -> { }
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

  Answer get(String path, String query, Token as) {
    return call("GET", path, query, as == null ? Map.of() : bearer(as), null);
  }
}
