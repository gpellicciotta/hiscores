package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.GameRepository.Changes;
import com.pellicciotta.hiscores.server.GameRepository.Game;
import com.pellicciotta.hiscores.server.RouteFixture.Answer;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.UserRepository.User;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GameRoutesTest {
  /** Games in memory with the behavior of {@link GameRepository} that the routes rely on. */
  private final class FakeGames implements GameRoutes.Store {
    final List<Game> games = new ArrayList<>();
    final List<String> notifications = new ArrayList<>();
    final List<String> prunes = new ArrayList<>();
    long nextId = 1;

    @Override
    public boolean hasName(String name) {
      return games.stream().anyMatch(game -> game.name().equals(name));
    }

    Game add(User owner, String name, int scoreCount) {
      Game game = new Game(nextId++, owner.id(), owner.name(), name, null, scoreCount, RouteFixture.START,
          RouteFixture.START, null, 1);
      games.add(game);
      return game;
    }

    @Override
    public Optional<Game> findById(long id) {
      return games.stream().filter(game -> game.id() == id).findFirst();
    }

    @Override
    public List<Game> pageGames(Paging.Fetch fetch, String text, Long ownerId) {
      List<Game> rows = new ArrayList<>(games);
      rows.removeIf(game -> game.deletionTime() != null);
      rows.removeIf(game -> text != null && !game.name().toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT)));
      rows.removeIf(game -> ownerId != null && game.ownerId() != ownerId);
      rows.sort(Comparator.comparing(Game::name));
      if (fetch.descending()) {
        rows = new ArrayList<>(rows.reversed());
      }
      String after = fetch.after() == null ? null : findById(fetch.after()).map(Game::name).orElse(null);
      String before = fetch.before() == null ? null : findById(fetch.before()).map(Game::name).orElse(null);
      return rows.stream()
          .filter(game -> after == null || game.name().compareTo(after) > 0)
          .filter(game -> before == null || game.name().compareTo(before) < 0)
          .limit(fetch.limit())
          .toList();
    }

    @Override
    public Game create(long ownerId, String name, String description, int scoreCount) {
      checkName(name, 0);
      User owner = fixture.user(ownerId);
      Game game = new Game(nextId++, ownerId, owner.name(), name, description, scoreCount, fixture.clock.instant(),
          fixture.clock.instant(), null, 1);
      games.add(game);
      return game;
    }

    @Override
    public Game update(long id, Long expectedRevision, Changes changes) {
      Game old = locked(id, expectedRevision);
      if (changes.name() != null) {
        checkName(changes.name(), id);
      }
      if (changes.scoreCount() != null && changes.scoreCount() < old.scoreCount()) {
        prunes.add(id + ":" + changes.scoreCount());
      }
      return replace(new Game(id, old.ownerId(), old.ownerName(), changes.name() == null ? old.name() : changes.name(),
          changes.hasDescription() ? changes.description() : old.description(),
          changes.scoreCount() == null ? old.scoreCount() : changes.scoreCount(), old.creationTime(),
          fixture.clock.instant(), old.deletionTime(), old.revision() + 1));
    }

    @Override
    public Game softDelete(long id, Long expectedRevision, Instant time) {
      Game old = locked(id, expectedRevision);
      if (old.deletionTime() != null) {
        throw new GameRepository.AlreadyDeletedException(id);
      }
      return replace(new Game(id, old.ownerId(), old.ownerName(), old.name(), old.description(), old.scoreCount(),
          old.creationTime(), fixture.clock.instant(), time, old.revision() + 1));
    }

    @Override
    public Game restore(long id, Long expectedRevision) {
      Game old = locked(id, expectedRevision);
      if (old.deletionTime() == null) {
        throw new GameRepository.NotDeletedException(id);
      }
      return replace(new Game(id, old.ownerId(), old.ownerName(), old.name(), old.description(), old.scoreCount(),
          old.creationTime(), fixture.clock.instant(), null, old.revision() + 1));
    }

    @Override
    public boolean deletePermanently(long id) {
      return games.removeIf(game -> game.id() == id);
    }

    @Override
    public void notifyGameRemoved(long ownerId, String gameName, boolean permanent) {
      notifications.add(ownerId + ":" + gameName + ":" + (permanent ? "permanent" : "recycle-bin"));
    }

    private Game locked(long id, Long expectedRevision) {
      Game game = findById(id).orElseThrow(() -> new HiscoreRepository.GameNotFoundException(id));
      if (expectedRevision != null && expectedRevision != game.revision()) {
        throw new GameRepository.StaleRevisionException(game);
      }
      return game;
    }

    private void checkName(String name, long exceptId) {
      for (Game other : games) {
        if (other.id() != exceptId && other.name().equals(name)) {
          throw new GameRepository.DuplicateGameNameException(new SQLException("duplicate"));
        }
      }
    }

    private Game replace(Game game) {
      games.replaceAll(existing -> existing.id() == game.id() ? game : existing);
      return game;
    }
  }

  private RouteFixture fixture;
  private FakeGames store;
  private User admin;
  private User hilde;
  private User otto;
  private Token adminSession;
  private Token hildeSession;
  private Token ottoSession;

  @BeforeEach
  void setUp() {
    fixture = new RouteFixture();
    store = new FakeGames();
    new GameRoutes(store, fixture.clock).register(fixture.router);
    admin = fixture.addUser("Ada Admin", "ada@example.com", true);
    hilde = fixture.addUser("Hilde Jansen", "hilde@example.com", false);
    otto = fixture.addUser("Otto", "otto@example.com", false);
    adminSession = fixture.addSession(admin, Duration.ofDays(30));
    hildeSession = fixture.addSession(hilde, Duration.ofDays(30));
    ottoSession = fixture.addSession(otto, Duration.ofDays(30));
  }

  private static Map<String, String> headers(Token as, String ifMatch) {
    Map<String, String> headers = new java.util.HashMap<>();
    if (as != null) {
      headers.putAll(RouteFixture.bearer(as));
    }
    if (ifMatch != null) {
      headers.put("If-Match", ifMatch);
    }
    return headers;
  }

  private Answer post(String path, Token as, String body) {
    return fixture.call("POST", path, null, headers(as, null), body);
  }

  private Answer put(String path, Token as, String ifMatch, String body) {
    return fixture.call("PUT", path, null, headers(as, ifMatch), body);
  }

  private Answer put(String path, Token as, String body) {
    return put(path, as, null, body);
  }

  private Answer delete(String path, Token as) {
    return fixture.call("DELETE", path, null, headers(as, null), null);
  }

  private void assertError(Answer answer, int status, String code) {
    assertEquals(status, answer.status);
    JsonObject body = answer.json();
    assertEquals("error", body.get("status").getAsString());
    assertEquals(code, body.get("code").getAsString());
  }

  private static List<String> names(JsonArray games) {
    List<String> names = new ArrayList<>();
    games.forEach(game -> names.add(game.getAsJsonObject().get("name").getAsString()));
    return names;
  }

  private static List<String> pageNames(JsonObject page) {
    return names(page.getAsJsonArray("elements"));
  }

  // --- list ---

  @Test
  void checksNameAvailabilityIncludingDeletedGamesAndExactCase() {
    Game deleted = store.add(hilde, "Snake", 25);
    put("/api/games/" + deleted.id(), hildeSession, "{\"delete\": true}");
    assertFalse(fixture.get("/api/games/name-availability", "name=Snake", hildeSession).json().get("available").getAsBoolean());
    assertTrue(fixture.get("/api/games/name-availability", "name=snake", hildeSession).json().get("available").getAsBoolean());
    assertError(fixture.get("/api/games/name-availability", "name=Snake", null), 401, "unauthorized");
    assertError(fixture.get("/api/games/name-availability", "name=%20", hildeSession), 400, "invalid-parameter");
  }

  @Test
  void listIsPublicOrderedByNameWithTheGameShape() {
    Game snake = store.add(hilde, "Snake", 25);
    store.add(otto, "Asteroids", 10);

    Answer answer = fixture.get("/api/games", null, null);

    assertEquals(200, answer.status);
    JsonArray games = answer.array();
    assertEquals(List.of("Asteroids", "Snake"), names(games));
    JsonObject json = games.get(1).getAsJsonObject();
    assertEquals(snake.id(), json.get("id").getAsLong());
    assertTrue(json.get("description").isJsonNull());
    assertEquals(25, json.get("score-count").getAsInt());
    assertEquals(hilde.id(), json.get("owner-id").getAsLong());
    assertEquals("Hilde Jansen", json.get("owner-name").getAsString());
    assertEquals("2026-12-01T10:00:00Z", json.get("creation-time").getAsString());
    assertEquals("2026-12-01T10:00:00Z", json.get("last-update-time").getAsString());
    assertTrue(json.get("deletion-time").isJsonNull());
    assertEquals(1, json.get("revision").getAsInt());
  }

  @Test
  void listLeavesOutGamesInTheRecycleBin() {
    store.add(hilde, "Snake", 25);
    Game old = store.add(hilde, "Pong", 25);
    put("/api/games/" + old.id(), hildeSession, "{\"delete\": true}");

    assertEquals(List.of("Snake"), names(fixture.get("/api/games", null, null).array()));
  }

  @Test
  void listFiltersByTextIgnoringCaseAndByOwner() {
    store.add(hilde, "Snake", 25);
    store.add(hilde, "Space Invaders", 25);
    store.add(otto, "Pac-Man", 25);

    assertEquals(List.of("Snake", "Space Invaders"), names(fixture.get("/api/games", "q=S", null).array()));
    assertEquals(List.of("Space Invaders"), names(fixture.get("/api/games", "q=invaders", null).array()));
    assertEquals(List.of("Pac-Man"), names(fixture.get("/api/games", "owner-id=" + otto.id(), null).array()));
    assertEquals(List.of("Snake"), names(fixture.get("/api/games", "q=sn&owner-id=" + hilde.id(), null).array()));
  }

  @Test
  void listAcceptsMeAsTheOwnerForARegisteredCaller() {
    store.add(hilde, "Snake", 25);
    store.add(otto, "Pac-Man", 25);

    assertEquals(List.of("Snake"), names(fixture.get("/api/games", "owner-id=me", hildeSession).array()));
    assertError(fixture.get("/api/games", "owner-id=me", null), 401, "unauthorized");
  }

  @Test
  void listRejectsAMalformedOwner() {
    assertError(fixture.get("/api/games", "owner-id=abc", null), 400, "invalid-parameter");
    assertError(fixture.get("/api/games", "owner-id=0", null), 400, "invalid-parameter");
  }

  @Test
  void listPagesByNameWithOpaqueBookmarks() {
    store.add(hilde, "Delta", 25);
    store.add(hilde, "Alpha", 25);
    store.add(hilde, "Echo", 25);
    store.add(hilde, "Bravo", 25);
    store.add(hilde, "Charlie", 25);

    JsonObject first = fixture.get("/api/games", "page=first&page-size=2", null).json();
    assertEquals(List.of("Alpha", "Bravo"), pageNames(first));
    assertTrue(first.get("start-bookmark").isJsonNull());

    JsonObject second = fixture.get("/api/games",
        "page=next&page-size=2&page-bookmark=" + first.get("end-bookmark").getAsString(), null).json();
    assertEquals(List.of("Charlie", "Delta"), pageNames(second));

    JsonObject third = fixture.get("/api/games",
        "page=next&page-size=2&page-bookmark=" + second.get("end-bookmark").getAsString(), null).json();
    assertEquals(List.of("Echo"), pageNames(third));
    assertTrue(third.get("end-bookmark").isJsonNull());

    JsonObject back = fixture.get("/api/games",
        "page=prev&page-size=2&page-bookmark=" + third.get("start-bookmark").getAsString(), null).json();
    assertEquals(List.of("Charlie", "Delta"), pageNames(back));

    JsonObject last = fixture.get("/api/games", "page=last&page-size=2", null).json();
    assertEquals(List.of("Delta", "Echo"), pageNames(last));
    assertTrue(last.get("end-bookmark").isJsonNull());
  }

  // --- create ---

  @Test
  void createNeedsASession() {
    assertError(post("/api/games", null, "{\"name\": \"Snake\"}"), 401, "unauthorized");
  }

  @Test
  void createAnswers201WithEtagLocationAndTheCallerAsOwner() {
    Answer answer = post("/api/games", hildeSession, "{\"name\": \"Snake\", \"description\": \"Arcade\"}");

    assertEquals(201, answer.status);
    JsonObject game = answer.json();
    assertEquals("Snake", game.get("name").getAsString());
    assertEquals("Arcade", game.get("description").getAsString());
    assertEquals(25, game.get("score-count").getAsInt());
    assertEquals(hilde.id(), game.get("owner-id").getAsLong());
    assertEquals(1, game.get("revision").getAsInt());
    assertEquals("\"1\"", answer.headers.get("ETag"));
    assertEquals("/api/games/" + game.get("id").getAsLong(), answer.headers.get("Location"));
  }

  @Test
  void createTakesAGivenScoreCount() {
    assertEquals(10, post("/api/games", hildeSession, "{\"name\": \"Snake\", \"score-count\": 10}").json()
        .get("score-count").getAsInt());
  }

  @Test
  void createRejectsADuplicateNameExactly() {
    store.add(otto, "Snake", 25);

    assertError(post("/api/games", hildeSession, "{\"name\": \"Snake\"}"), 409, "duplicate-game-name");
    assertEquals(201, post("/api/games", hildeSession, "{\"name\": \"snake\"}").status);
  }

  @Test
  void createRejectsInvalidBodies() {
    String longName = "x".repeat(101);
    for (String body : List.of("{}", "{\"name\": \"\"}", "{\"name\": \"  \"}", "{\"name\": 5}",
        "{\"name\": \"" + longName + "\"}", "{\"name\": \"A\", \"score-count\": 2}",
        "{\"name\": \"A\", \"score-count\": 1001}", "{\"name\": \"A\", \"score-count\": 25.5}",
        "{\"name\": \"A\", \"score-count\": \"25\"}", "{\"name\": \"A\", \"description\": \"" + "d".repeat(1001) + "\"}",
        "{\"name\": \"A\", \"owner-id\": 3}", "{\"name\": \"A\", \"delete\": true}", "[]", "not json")) {
      assertError(post("/api/games", hildeSession, body), 400, "invalid-body");
    }
    assertTrue(store.games.isEmpty());
  }

  // --- get ---

  @Test
  void getIsPublicAndCarriesTheEtag() {
    Game snake = store.add(hilde, "Snake", 25);

    Answer answer = fixture.get("/api/games/" + snake.id(), null, null);

    assertEquals(200, answer.status);
    assertEquals("Snake", answer.json().get("name").getAsString());
    assertEquals("\"1\"", answer.headers.get("ETag"));
  }

  @Test
  void getAnswers404ForAnUnknownGameAnd400ForABadIdentifier() {
    assertError(fixture.get("/api/games/99", null, null), 404, "unknown-game");
    assertError(fixture.get("/api/games/abc", null, null), 400, "invalid-identifier");
  }

  @Test
  void getHidesAGameInTheRecycleBinFromEveryoneButItsOwnerAndAdmins() {
    Game snake = store.add(hilde, "Snake", 25);
    put("/api/games/" + snake.id(), hildeSession, "{\"delete\": true}");
    String path = "/api/games/" + snake.id();

    assertError(fixture.get(path, null, null), 404, "unknown-game");
    assertError(fixture.get(path, null, ottoSession), 404, "unknown-game");
    Answer owner = fixture.get(path, null, hildeSession);
    assertEquals(200, owner.status);
    assertEquals("2026-12-01T10:00:00Z", owner.json().get("deletion-time").getAsString());
    assertEquals("\"2\"", owner.headers.get("ETag"));
    assertEquals(200, fixture.get(path, null, adminSession).status);
  }

  // --- update ---

  @Test
  void updateNeedsTheOwnerOrAnAdmin() {
    Game snake = store.add(hilde, "Snake", 25);
    String path = "/api/games/" + snake.id();

    assertError(put(path, null, "{\"score-count\": 10}"), 401, "unauthorized");
    assertError(put(path, ottoSession, "{\"score-count\": 10}"), 403, "forbidden");
    assertEquals(200, put(path, hildeSession, "{\"score-count\": 10}").status);
    assertEquals(200, put(path, adminSession, "{\"score-count\": 11}").status);
  }

  @Test
  void updateAnswersTheGameWithItsNewEtagAndKeepsTheOwner() {
    Game snake = store.add(hilde, "Snake", 25);

    Answer answer = put("/api/games/" + snake.id(), adminSession, "{\"name\": \"Snake II\", \"description\": \"New\"}");

    assertEquals(200, answer.status);
    assertEquals("Snake II", answer.json().get("name").getAsString());
    assertEquals("New", answer.json().get("description").getAsString());
    assertEquals(hilde.id(), answer.json().get("owner-id").getAsLong());
    assertEquals(2, answer.json().get("revision").getAsInt());
    assertEquals("\"2\"", answer.headers.get("ETag"));
  }

  @Test
  void updateChangesOnlyTheGivenFieldsAndNullClearsTheDescription() {
    Game snake = store.add(hilde, "Snake", 25);
    String path = "/api/games/" + snake.id();
    put(path, hildeSession, "{\"description\": \"Arcade\"}");

    JsonObject cleared = put(path, hildeSession, "{\"description\": null}").json();

    assertEquals("Snake", cleared.get("name").getAsString());
    assertEquals(25, cleared.get("score-count").getAsInt());
    assertTrue(cleared.get("description").isJsonNull());
  }

  @Test
  void updateLoweringTheScoreCountPrunesAndRaisingItDoesNot() {
    Game snake = store.add(hilde, "Snake", 25);
    String path = "/api/games/" + snake.id();

    put(path, hildeSession, "{\"score-count\": 30}");
    assertTrue(store.prunes.isEmpty());
    put(path, hildeSession, "{\"score-count\": 10}");
    assertEquals(List.of(snake.id() + ":10"), store.prunes);
  }

  @Test
  void updateWithAMatchingIfMatchSucceeds() {
    Game snake = store.add(hilde, "Snake", 25);
    String path = "/api/games/" + snake.id();

    assertEquals(200, put(path, hildeSession, "\"1\"", "{\"score-count\": 10}").status);
    assertEquals(200, put(path, hildeSession, "\"2\"", "{\"score-count\": 11}").status);
    assertEquals(200, put(path, hildeSession, "*", "{\"score-count\": 12}").status);
  }

  @Test
  void updateWithAStaleIfMatchChangesNothingAndAnswers412WithTheCurrentGame() {
    Game snake = store.add(hilde, "Snake", 25);
    String path = "/api/games/" + snake.id();
    put(path, hildeSession, "{\"score-count\": 10}");

    Answer answer = put(path, hildeSession, "\"1\"", "{\"score-count\": 20}");

    assertError(answer, 412, "stale-revision");
    assertEquals("\"2\"", answer.headers.get("ETag"));
    JsonObject current = answer.json().getAsJsonObject("game");
    assertEquals(10, current.get("score-count").getAsInt());
    assertEquals(2, current.get("revision").getAsInt());
    assertEquals(10, store.findById(snake.id()).orElseThrow().scoreCount());
  }

  @Test
  void updateTreatsAnIfMatchThatCannotBeARevisionAsStaleAndAMalformedOneAsInvalid() {
    Game snake = store.add(hilde, "Snake", 25);
    String path = "/api/games/" + snake.id();

    assertError(put(path, hildeSession, "\"abc\"", "{\"score-count\": 10}"), 412, "stale-revision");
    assertError(put(path, hildeSession, "W/\"1\"", "{\"score-count\": 10}"), 412, "stale-revision");
    assertError(put(path, hildeSession, "1", "{\"score-count\": 10}"), 400, "invalid-parameter");
    assertEquals(25, store.findById(snake.id()).orElseThrow().scoreCount());
  }

  @Test
  void updateRejectsADuplicateNameButAllowsKeepingItsOwn() {
    store.add(otto, "Pong", 25);
    Game snake = store.add(hilde, "Snake", 25);
    String path = "/api/games/" + snake.id();

    assertError(put(path, hildeSession, "{\"name\": \"Pong\"}"), 409, "duplicate-game-name");
    assertEquals(200, put(path, hildeSession, "{\"name\": \"Snake\"}").status);
  }

  @Test
  void updateAnswers404ForAnUnknownGameAndHidesARecycledGameFromOthers() {
    Game snake = store.add(hilde, "Snake", 25);
    put("/api/games/" + snake.id(), hildeSession, "{\"delete\": true}");

    assertError(put("/api/games/99", hildeSession, "{\"score-count\": 10}"), 404, "unknown-game");
    assertError(put("/api/games/" + snake.id(), ottoSession, "{\"score-count\": 10}"), 404, "unknown-game");
  }

  @Test
  void updateRejectsInvalidBodies() {
    Game snake = store.add(hilde, "Snake", 25);
    for (String body : List.of("{}", "{\"name\": \"\"}", "{\"name\": null}", "{\"score-count\": 2}",
        "{\"score-count\": null}", "{\"score-count\": 1001}", "{\"owner-id\": 1}", "{\"unknown\": 1}",
        "{\"delete\": false}", "{\"delete\": true, \"undo-delete\": true}", "{\"delete\": true, \"name\": \"X\"}",
        "{\"undo-delete\": true, \"score-count\": 10}", "{\"description\": 5}")) {
      assertError(put("/api/games/" + snake.id(), hildeSession, body), 400, "invalid-body");
    }
    assertEquals(1, store.findById(snake.id()).orElseThrow().revision());
  }

  // --- soft delete and restore ---

  @Test
  void deleteMovesTheGameToTheRecycleBinAndUndoDeleteRestoresIt() {
    Game snake = store.add(hilde, "Snake", 25);
    String path = "/api/games/" + snake.id();
    fixture.clock.advance(Duration.ofSeconds(60));

    Answer deleted = put(path, hildeSession, "{\"delete\": true}");

    assertEquals(200, deleted.status);
    assertEquals("2026-12-01T10:01:00Z", deleted.json().get("deletion-time").getAsString());
    assertEquals("\"2\"", deleted.headers.get("ETag"));

    Answer restored = put(path, hildeSession, "{\"undo-delete\": true}");

    assertEquals(200, restored.status);
    assertTrue(restored.json().get("deletion-time").isJsonNull());
    assertEquals(3, restored.json().get("revision").getAsInt());
    assertEquals("\"3\"", restored.headers.get("ETag"));
  }

  @Test
  void aRepeatedDeleteAndAnUndoOfALiveGameConflict() {
    Game snake = store.add(hilde, "Snake", 25);
    String path = "/api/games/" + snake.id();

    assertError(put(path, hildeSession, "{\"undo-delete\": true}"), 409, "not-deleted");
    put(path, hildeSession, "{\"delete\": true}");
    assertError(put(path, hildeSession, "{\"delete\": true}"), 409, "already-deleted");
  }

  @Test
  void deleteAndUndoDeleteHonorIfMatch() {
    Game snake = store.add(hilde, "Snake", 25);
    String path = "/api/games/" + snake.id();

    assertError(put(path, hildeSession, "\"7\"", "{\"delete\": true}"), 412, "stale-revision");
    assertNull(store.findById(snake.id()).orElseThrow().deletionTime());
    assertEquals(200, put(path, hildeSession, "\"1\"", "{\"delete\": true}").status);
    assertError(put(path, hildeSession, "\"1\"", "{\"undo-delete\": true}"), 412, "stale-revision");
  }

  @Test
  void anAdminWhoMovesAnotherUsersGameToTheRecycleBinNotifiesTheOwner() {
    Game snake = store.add(hilde, "Snake", 25);

    put("/api/games/" + snake.id(), adminSession, "{\"delete\": true}");

    assertEquals(List.of(hilde.id() + ":Snake:recycle-bin"), store.notifications);
  }

  @Test
  void noNotificationWhenTheOwnerOrAnAdminOwnerDeletesOrWhenAnAdminRestores() {
    Game mine = store.add(admin, "Mine", 25);
    Game snake = store.add(hilde, "Snake", 25);

    put("/api/games/" + snake.id(), hildeSession, "{\"delete\": true}");
    put("/api/games/" + snake.id(), adminSession, "{\"undo-delete\": true}");
    put("/api/games/" + mine.id(), adminSession, "{\"delete\": true}");

    assertTrue(store.notifications.isEmpty());
  }

  // --- permanent delete ---

  @Test
  void permanentDeleteNeedsTheAdminRole() {
    Game snake = store.add(hilde, "Snake", 25);
    String path = "/api/games/" + snake.id();

    assertError(delete(path, null), 401, "unauthorized");
    assertError(delete(path, hildeSession), 403, "forbidden");
    assertEquals(1, store.games.size());
  }

  @Test
  void permanentDeleteRemovesTheGameAnswersAResultAndNotifiesTheOwner() {
    Game snake = store.add(hilde, "Snake", 25);

    Answer answer = delete("/api/games/" + snake.id(), adminSession);

    assertEquals(200, answer.status);
    assertEquals("ok", answer.json().get("status").getAsString());
    assertTrue(store.games.isEmpty());
    assertEquals(List.of(hilde.id() + ":Snake:permanent"), store.notifications);
  }

  @Test
  void permanentDeleteWorksOnAGameInTheRecycleBinAndSkipsTheNotificationForAnAdminOwner() {
    Game mine = store.add(admin, "Mine", 25);
    Game snake = store.add(hilde, "Snake", 25);
    put("/api/games/" + snake.id(), hildeSession, "{\"delete\": true}");

    assertEquals(200, delete("/api/games/" + snake.id(), adminSession).status);
    assertEquals(200, delete("/api/games/" + mine.id(), adminSession).status);

    assertEquals(List.of(hilde.id() + ":Snake:permanent"), store.notifications);
  }

  @Test
  void permanentDeleteAnswers404ForAnUnknownGame() {
    assertError(delete("/api/games/99", adminSession), 404, "unknown-game");
    assertFalse(store.notifications.contains("x"));
  }
}
