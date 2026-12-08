package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.GameRepository.Game;
import com.pellicciotta.hiscores.server.RouteFixture.Answer;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.TokenRepository.Type;
import com.pellicciotta.hiscores.server.UserRepository.User;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AddScoreTokenRoutesTest {
  /** Games and {@code add-score} tokens in memory, with the behavior of the repositories that the routes rely on. */
  private final class FakeStore implements AddScoreTokenRoutes.Store {
    final List<Game> games = new ArrayList<>();

    Game addGame(User owner, String name, Instant deletionTime) {
      Game game = new Game(games.size() + 1L, owner.id(), owner.name(), name, null, 25, RouteFixture.START,
          RouteFixture.START, deletionTime, 1);
      games.add(game);
      return game;
    }

    List<Token> tokensOf(long gameId) {
      Instant now = fixture.clock.instant();
      return fixture.tokens.stream()
          .filter(token -> token.type() == Type.ADD_SCORE && token.gameId() == gameId && !token.isExpiredAt(now))
          .toList();
    }

    @Override
    public Optional<Game> findGame(long id) {
      return games.stream().filter(game -> game.id() == id).findFirst();
    }

    @Override
    public List<Token> pageAddScore(long gameId, Paging.Fetch fetch) {
      return RouteFixture.select(tokensOf(gameId), Token::id, fetch);
    }

    @Override
    public Optional<Token> findAddScore(long gameId, long tokenId) {
      return tokensOf(gameId).stream().filter(token -> token.id() == tokenId).findFirst();
    }

    @Override
    public Token createAddScore(long gameId, Instant expiryTime) {
      return fixture.addAddScore(gameId, findGame(gameId).orElseThrow().name(), expiryTime);
    }

    @Override
    public boolean revokeAddScore(long gameId, long tokenId) {
      return fixture.tokens.removeIf(
          token -> token.id() == tokenId && token.type() == Type.ADD_SCORE && token.gameId() == gameId);
    }

    @Override
    public int revokeAllAddScore(long gameId) {
      int before = fixture.tokens.size();
      fixture.tokens.removeIf(token -> token.type() == Type.ADD_SCORE && token.gameId() == gameId);
      return before - fixture.tokens.size();
    }
  }

  private RouteFixture fixture;
  private FakeStore store;
  private User admin;
  private User hilde;
  private User otto;
  private Token adminSession;
  private Token hildeSession;
  private Token ottoSession;
  private Game snake;
  private Game tetris;
  private String base;

  @BeforeEach
  void setUp() {
    fixture = new RouteFixture();
    store = new FakeStore();
    new AddScoreTokenRoutes(store, fixture.clock).register(fixture.router);
    admin = fixture.addUser("Ada Admin", "ada@example.com", true);
    hilde = fixture.addUser("Hilde Jansen", "hilde@example.com", false);
    otto = fixture.addUser("Otto", "otto@example.com", false);
    adminSession = fixture.addSession(admin, Duration.ofDays(30));
    hildeSession = fixture.addSession(hilde, Duration.ofDays(30));
    ottoSession = fixture.addSession(otto, Duration.ofDays(30));
    snake = store.addGame(hilde, "Snake", null);
    tetris = store.addGame(otto, "Tetris", null);
    base = "/api/games/" + snake.id() + "/add-score-tokens";
  }

  private Answer call(String method, String path, String query, Token as, String body) {
    return fixture.call(method, path, query, as == null ? Map.of() : RouteFixture.bearer(as), body);
  }

  private Answer list(Token as) {
    return call("GET", base, null, as, null);
  }

  private void assertError(Answer answer, int status, String code) {
    assertEquals(status, answer.status);
    assertEquals(code, answer.json().get("code").getAsString());
  }

  private static List<Long> ids(JsonArray tokens) {
    List<Long> ids = new ArrayList<>();
    tokens.forEach(token -> ids.add(token.getAsJsonObject().get("id").getAsLong()));
    return ids;
  }

  private Token shareOf(Game game) {
    return fixture.addAddScore(game.id(), game.name());
  }

  // --- roles ---

  @Test
  void everyRouteNeedsASession() {
    Token token = shareOf(snake);
    String one = base + "/" + token.id();

    assertError(call("GET", base, null, null, null), 401, "unauthorized");
    assertError(call("POST", base, null, null, "{}"), 401, "unauthorized");
    assertError(call("GET", one, null, null, null), 401, "unauthorized");
    assertError(call("DELETE", one, null, null, null), 401, "unauthorized");
    assertError(call("DELETE", base, null, null, null), 401, "unauthorized");
  }

  @Test
  void anAddScoreTokenIsNotASession() {
    Token token = shareOf(snake);

    assertError(list(token), 401, "unauthorized");
    assertError(call("POST", base, null, token, "{}"), 401, "unauthorized");
    assertError(call("DELETE", base, null, token, null), 401, "unauthorized");
  }

  @Test
  void aRegisteredUserWhoDoesNotOwnTheGameGetsForbidden() {
    Token token = shareOf(snake);
    String one = base + "/" + token.id();

    assertError(list(ottoSession), 403, "forbidden");
    assertError(call("POST", base, null, ottoSession, "{}"), 403, "forbidden");
    assertError(call("GET", one, null, ottoSession, null), 403, "forbidden");
    assertError(call("DELETE", one, null, ottoSession, null), 403, "forbidden");
    assertError(call("DELETE", base, null, ottoSession, null), 403, "forbidden");
    assertTrue(fixture.tokens.contains(token));
  }

  @Test
  void theOwnerAndAnAdminManageTheTokens() {
    shareOf(snake);

    assertEquals(200, list(hildeSession).status);
    assertEquals(200, list(adminSession).status);
    assertEquals(201, call("POST", base, null, adminSession, "{}").status);
    assertEquals(201, call("POST", base, null, hildeSession, "{}").status);
  }

  @Test
  void anUnknownGameReturnsNotFoundOnEveryRoute() {
    String missing = "/api/games/99/add-score-tokens";

    assertError(call("GET", missing, null, adminSession, null), 404, "unknown-game");
    assertError(call("POST", missing, null, adminSession, "{}"), 404, "unknown-game");
    assertError(call("GET", missing + "/1", null, adminSession, null), 404, "unknown-game");
    assertError(call("DELETE", missing + "/1", null, adminSession, null), 404, "unknown-game");
    assertError(call("DELETE", missing, null, adminSession, null), 404, "unknown-game");
  }

  @Test
  void aGameInTheRecycleBinIsHiddenFromEveryoneButItsOwnerAndAdmins() {
    Game gone = store.addGame(hilde, "Pong", RouteFixture.START);
    String path = "/api/games/" + gone.id() + "/add-score-tokens";

    assertError(call("GET", path, null, ottoSession, null), 404, "unknown-game");
    assertEquals(200, call("GET", path, null, hildeSession, null).status);
    assertEquals(200, call("GET", path, null, adminSession, null).status);
  }

  @Test
  void aMalformedIdentifierIsRejected() {
    assertError(call("GET", "/api/games/abc/add-score-tokens", null, adminSession, null), 400, "invalid-identifier");
    assertError(call("GET", base + "/abc", null, adminSession, null), 400, "invalid-identifier");
  }

  // --- list ---

  @Test
  void listShowsTheTokensOfTheGameOldestFirstWithTheirSecret() {
    Token first = shareOf(snake);
    shareOf(tetris);
    Token second = shareOf(snake);

    Answer answer = list(hildeSession);

    assertEquals(200, answer.status);
    assertEquals(List.of(first.id(), second.id()), ids(answer.array()));
    JsonObject element = answer.array().get(0).getAsJsonObject();
    assertEquals(first.secret(), element.get("bearer-token").getAsString());
    assertEquals(snake.id(), element.get("game-id").getAsLong());
    assertEquals("2026-12-01T10:00:00Z", element.get("creation-time").getAsString());
    assertEquals("2026-12-01T10:00:00Z", element.get("last-activity-time").getAsString());
    assertTrue(element.get("expiry-time").isJsonNull());
  }

  @Test
  void listOmitsSessionsAndExpiredTokens() {
    Token live = fixture.addAddScore(snake.id(), "Snake", RouteFixture.START.plus(Duration.ofHours(1)));
    fixture.addAddScore(snake.id(), "Snake", RouteFixture.START.plus(Duration.ofMinutes(5)));
    fixture.clock.advance(Duration.ofMinutes(10));

    Answer answer = list(hildeSession);

    assertEquals(List.of(live.id()), ids(answer.array()));
    assertEquals("2026-12-01T11:00:00Z",
        answer.array().get(0).getAsJsonObject().get("expiry-time").getAsString());
  }

  @Test
  void listIsEmptyForAGameWithoutTokens() {
    Answer answer = list(hildeSession);

    assertEquals(200, answer.status);
    assertEquals(0, answer.array().size());
  }

  @Test
  void listPagesInAscendingOrder() {
    List<Long> all = new ArrayList<>();
    for (int index = 0; index < 5; index++) {
      all.add(shareOf(snake).id());
    }

    JsonObject first = call("GET", base, "page=first&page-size=2", hildeSession, null).json();
    assertEquals(all.subList(0, 2), ids(first.getAsJsonArray("elements")));
    assertTrue(first.get("start-bookmark").isJsonNull());
    String end = first.get("end-bookmark").getAsString();

    JsonObject second = call("GET", base, "page=next&page-size=2&page-bookmark=" + end, hildeSession, null).json();
    assertEquals(all.subList(2, 4), ids(second.getAsJsonArray("elements")));

    JsonObject last = call("GET", base, "page=last&page-size=2", hildeSession, null).json();
    assertEquals(all.subList(3, 5), ids(last.getAsJsonArray("elements")));
    assertTrue(last.get("end-bookmark").isJsonNull());
    assertEquals(2, last.get("page-size").getAsInt());
  }

  @Test
  void listRejectsABadPagingParameter() {
    assertError(call("GET", base, "page=first&page-size=201", hildeSession, null), 400, "invalid-parameter");
    assertError(call("GET", base, "page=next", hildeSession, null), 400, "invalid-parameter");
  }

  // --- create ---

  @Test
  void createReturnsAFreshTokenForTheGame() {
    Answer answer = call("POST", base, null, hildeSession, "{}");

    assertEquals(201, answer.status);
    JsonObject json = answer.json();
    long id = json.get("id").getAsLong();
    assertEquals("/api/games/" + snake.id() + "/add-score-tokens/" + id, answer.headers.get("Location"));
    assertEquals(snake.id(), json.get("game-id").getAsLong());
    assertTrue(json.get("expiry-time").isJsonNull());
    assertEquals("2026-12-01T10:00:00Z", json.get("creation-time").getAsString());
    String secret = json.get("bearer-token").getAsString();
    assertFalse(secret.isEmpty());
    Token stored = fixture.findActiveBySecret(secret).orElseThrow();
    assertEquals(id, stored.id());
    assertEquals(Type.ADD_SCORE, stored.type());
    assertEquals(snake.id(), stored.gameId());
  }

  @Test
  void createAcceptsAMissingOrBlankBody() {
    assertEquals(201, call("POST", base, null, hildeSession, null).status);
    assertEquals(201, call("POST", base, null, hildeSession, "").status);
    assertEquals(201, call("POST", base, null, hildeSession, "  \n").status);
    assertEquals(3, store.tokensOf(snake.id()).size());
  }

  @Test
  void createStoresAFutureExpiryTimeInUtc() {
    Answer answer = call("POST", base, null, hildeSession, "{\"expiry-time\": \"2027-01-01T01:00:00+01:00\"}");

    assertEquals(201, answer.status);
    assertEquals("2027-01-01T00:00:00Z", answer.json().get("expiry-time").getAsString());
    assertEquals(Instant.parse("2027-01-01T00:00:00Z"), fixture.tokens.getLast().expiryTime());
  }

  @Test
  void createTreatsANullExpiryTimeAsNone() {
    Answer answer = call("POST", base, null, hildeSession, "{\"expiry-time\": null}");

    assertEquals(201, answer.status);
    assertTrue(answer.json().get("expiry-time").isJsonNull());
  }

  @Test
  void createRejectsAnExpiryTimeThatIsNotInTheFuture() {
    int before = fixture.tokens.size();
    String now = "{\"expiry-time\": \"2026-12-01T10:00:00Z\"}";
    String past = "{\"expiry-time\": \"2026-11-30T10:00:00Z\"}";

    assertError(call("POST", base, null, hildeSession, now), 400, "invalid-body");
    assertError(call("POST", base, null, hildeSession, past), 400, "invalid-body");
    assertEquals(before, fixture.tokens.size());
  }

  @Test
  void createRejectsABadBody() {
    String[] bodies = {"{\"expiry-time\": \"tomorrow\"}", "{\"expiry-time\": \"2027-01-01\"}", "{\"expiry-time\": 5}",
        "{\"expiry-time\": true}", "{\"expiry\": \"2027-01-01T00:00:00Z\"}", "{", "[]", "{} {}"};
    int before = fixture.tokens.size();
    for (String body : bodies) {
      assertError(call("POST", base, null, hildeSession, body), 400, "invalid-body");
    }
    assertEquals(before, fixture.tokens.size());
  }

  // --- get ---

  @Test
  void getReturnsOneTokenWithItsSecret() {
    Token token = shareOf(snake);

    Answer answer = call("GET", base + "/" + token.id(), null, hildeSession, null);

    assertEquals(200, answer.status);
    assertEquals(token.id(), answer.json().get("id").getAsLong());
    assertEquals(token.secret(), answer.json().get("bearer-token").getAsString());
    assertEquals(snake.id(), answer.json().get("game-id").getAsLong());
  }

  @Test
  void getHidesATokenOfAnotherGameAnExpiredTokenAndASession() {
    Token other = shareOf(tetris);
    Token expired = fixture.addAddScore(snake.id(), "Snake", RouteFixture.START.plus(Duration.ofMinutes(1)));
    fixture.clock.advance(Duration.ofMinutes(2));

    assertError(call("GET", base + "/" + other.id(), null, adminSession, null), 404, "unknown-token");
    assertError(call("GET", base + "/" + expired.id(), null, adminSession, null), 404, "unknown-token");
    assertError(call("GET", base + "/" + hildeSession.id(), null, adminSession, null), 404, "unknown-token");
    assertError(call("GET", base + "/999", null, adminSession, null), 404, "unknown-token");
  }

  // --- revoke ---

  @Test
  void revokeDeletesOneToken() {
    Token token = shareOf(snake);
    Token keep = shareOf(snake);

    Answer answer = call("DELETE", base + "/" + token.id(), null, hildeSession, null);

    assertEquals(204, answer.status);
    assertEquals(0, answer.body.size());
    assertFalse(fixture.tokens.contains(token));
    assertTrue(fixture.tokens.contains(keep));
    assertTrue(fixture.findActiveBySecret(token.secret()).isEmpty());
    assertError(call("DELETE", base + "/" + token.id(), null, hildeSession, null), 404, "unknown-token");
  }

  @Test
  void revokeNeverDeletesATokenOfAnotherGameOrASession() {
    Token other = shareOf(tetris);

    assertError(call("DELETE", base + "/" + other.id(), null, adminSession, null), 404, "unknown-token");
    assertTrue(fixture.tokens.contains(other));
    assertError(call("DELETE", base + "/" + hildeSession.id(), null, adminSession, null), 404, "unknown-token");
    assertTrue(fixture.tokens.contains(hildeSession));
  }

  // --- revoke all ---

  @Test
  void revokeAllDeletesEveryTokenOfTheGameOnly() {
    shareOf(snake);
    shareOf(snake);
    Token other = shareOf(tetris);

    Answer answer = call("DELETE", base, null, hildeSession, null);

    assertEquals(204, answer.status);
    assertEquals(0, answer.body.size());
    assertTrue(store.tokensOf(snake.id()).isEmpty());
    assertTrue(fixture.tokens.contains(other));
    assertTrue(fixture.tokens.contains(hildeSession));
  }

  @Test
  void revokeAllIsSafeToRepeat() {
    assertEquals(204, call("DELETE", base, null, hildeSession, null).status);
    assertEquals(204, call("DELETE", base, null, adminSession, null).status);
  }
}
