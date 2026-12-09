package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.GameRepository.Game;
import com.pellicciotta.hiscores.server.HiscoreRepository.RestoreResult;
import com.pellicciotta.hiscores.server.HiscoreRepository.ScoreDetail;
import com.pellicciotta.hiscores.server.RouteFixture.Answer;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.UserRepository.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ScoreRoutesTest {
  /** Games and scores in memory, with the ranking, pruning, and recycle bin rules of {@link HiscoreRepository}. */
  static final class FakeScoreStore implements ScoreRoutes.Store {
    /** One stored score. */
    static final class Row {
      long id;
      long gameId;
      Long playerId;
      String playerName;
      long score;
      Instant achieved;
      Instant created;
      Instant deleted;
      Long deletedBy;
    }

    final List<Game> games = new ArrayList<>();
    final List<Row> rows = new ArrayList<>();
    private final Supplier<List<User>> users;
    private final Clock clock;
    private long nextId = 1;

    FakeScoreStore(Supplier<List<User>> users, Clock clock) {
      this.users = users;
      this.clock = clock;
    }

    Game addGame(User owner, String name, Instant deletionTime, int scoreCount) {
      Game game = new Game(games.size() + 1L, owner.id(), owner.name(), name, null, scoreCount, RouteFixture.START,
          RouteFixture.START, deletionTime, 1);
      games.add(game);
      return game;
    }

    Row seed(Game game, Long playerId, String playerName, long score, Instant achieved) {
      Row row = new Row();
      row.id = nextId++;
      row.gameId = game.id();
      row.playerId = playerId;
      row.playerName = playerName;
      row.score = score;
      row.achieved = achieved;
      row.created = clock.instant().plusMillis(row.id);
      rows.add(row);
      return row;
    }

    List<Row> live(long gameId) {
      return rows.stream().filter(row -> row.gameId == gameId && row.deleted == null).toList();
    }

    private static ScoreEntry entry(Row row) {
      return new ScoreEntry(row.id, row.gameId, row.playerId, row.playerName, row.score, row.achieved, row.created);
    }

    private int rankOf(Row row) {
      return ScoreRanking.rankOf(live(row.gameId).stream().filter(other -> other != row).map(FakeScoreStore::entry)
          .toList(), entry(row));
    }

    private Game game(long id) {
      return games.stream().filter(game -> game.id() == id).findFirst().orElseThrow();
    }

    private ScoreDetail detail(Row row) {
      return new ScoreDetail(row.id, row.gameId, game(row.gameId).name(), row.playerId, row.playerName, row.score,
          row.deleted == null ? rankOf(row) : null, row.achieved, row.created, row.deleted, row.deletedBy);
    }

    private int prune(long gameId) {
      int scoreCount = game(gameId).scoreCount();
      List<Row> ordered = live(gameId).stream()
          .sorted((a, b) -> ScoreRanking.ORDER.compare(entry(a), entry(b))).toList();
      List<Row> excess = ordered.size() > scoreCount ? ordered.subList(scoreCount, ordered.size()) : List.of();
      int count = excess.size();
      rows.removeAll(new ArrayList<>(excess));
      return count;
    }

    @Override
    public Optional<Game> findGame(long id) {
      return games.stream().filter(game -> game.id() == id).findFirst();
    }

    @Override
    public AddScoreResult addScore(long gameId, Long playerId, String playerName, long score, Instant achievementTime) {
      Game game = findGame(gameId).filter(found -> found.deletionTime() == null)
          .orElseThrow(() -> new HiscoreRepository.GameNotFoundException(gameId));
      Row row = seed(game, playerId, playerName, score, achievementTime);
      int rank = rankOf(row);
      if (!ScoreRanking.qualifies(rank, game.scoreCount())) {
        rows.remove(row);
        return new AddScoreResult(false, rank, null);
      }
      prune(gameId);
      return new AddScoreResult(true, rank, row.id);
    }

    @Override
    public List<ScoreEntry> topScores(long gameId, int limit) {
      return live(gameId).stream().map(FakeScoreStore::entry).sorted(ScoreRanking.ORDER).limit(limit).toList();
    }

    @Override
    public Optional<ScoreDetail> findScore(long gameId, long scoreId) {
      return rows.stream().filter(row -> row.id == scoreId && row.gameId == gameId).findFirst().map(this::detail);
    }

    @Override
    public void softDeleteScore(long scoreId, Long deletedByUserId) {
      Row row = rows.stream().filter(found -> found.id == scoreId && found.deleted == null).findFirst()
          .orElseThrow(() -> new HiscoreRepository.ScoreNotFoundException(scoreId));
      row.deleted = clock.instant();
      row.deletedBy = deletedByUserId;
    }

    @Override
    public RestoreResult restoreScore(long scoreId) {
      Row row = rows.stream().filter(found -> found.id == scoreId && found.deleted != null).findFirst()
          .orElseThrow(() -> new HiscoreRepository.ScoreNotFoundException(scoreId));
      Game game = game(row.gameId);
      if (game.deletionTime() != null) {
        throw new HiscoreRepository.GameNotFoundException(game.id());
      }
      int rank = rankOf(row);
      if (!ScoreRanking.qualifies(rank, game.scoreCount())) {
        return new RestoreResult(false, rank, 0);
      }
      row.deleted = null;
      row.deletedBy = null;
      return new RestoreResult(true, rank, prune(game.id()));
    }

    @Override
    public List<ScoreDetail> scoresOfUser(long userId) {
      return rows.stream()
          .filter(row -> row.deleted == null && row.playerId != null && row.playerId == userId
              && game(row.gameId).deletionTime() == null)
          .map(this::detail)
          .sorted(java.util.Comparator.comparing(ScoreDetail::gameName).thenComparing(ScoreDetail::rank))
          .toList();
    }

    @Override
    public boolean userExists(long userId) {
      return users.get().stream().anyMatch(user -> user.id() == userId);
    }
  }

  /** Records the notifications the routes ask for. */
  static final class FakeNotifier implements Notifier {
    final List<String> events = new ArrayList<>();
    boolean failing;

    @Override
    public void scoreSubmitted(Game game, String playerName, long score, int rank) {
      if (failing) {
        throw new IllegalStateException("notification failed");
      }
      events.add("submitted:" + game.ownerId() + ":" + game.name() + ":" + playerName + ":" + score + ":" + rank);
    }

    @Override
    public void scoreRemoved(long playerId, String gameName, long score) {
      if (failing) {
        throw new IllegalStateException("notification failed");
      }
      events.add("removed:" + playerId + ":" + gameName + ":" + score);
    }
  }

  private static final Instant EARLY = RouteFixture.START.minus(Duration.ofHours(5));

  private RouteFixture fixture;
  private FakeScoreStore store;
  private FakeNotifier notifier;
  private User admin;
  private User hilde;
  private User otto;
  private Token adminSession;
  private Token hildeSession;
  private Token ottoSession;
  private Game snake;
  private Game tetris;

  @BeforeEach
  void setUp() {
    fixture = new RouteFixture();
    store = new FakeScoreStore(() -> fixture.users, fixture.clock);
    notifier = new FakeNotifier();
    new ScoreRoutes(store, notifier, fixture.clock).register(fixture.router);
    admin = fixture.addUser("Ada Admin", "ada@example.com", true);
    hilde = fixture.addUser("Hilde Jansen", "hilde@example.com", false);
    otto = fixture.addUser("Otto", "otto@example.com", false);
    adminSession = fixture.addSession(admin, Duration.ofDays(30));
    hildeSession = fixture.addSession(hilde, Duration.ofDays(30));
    ottoSession = fixture.addSession(otto, Duration.ofDays(30));
    snake = store.addGame(hilde, "Snake", null, 25);
    tetris = store.addGame(otto, "Tetris", null, 25);
  }

  private String scores(Game game) {
    return "/api/games/" + game.id() + "/scores";
  }

  private Answer call(String method, String path, String query, Token as, String body) {
    return fixture.call(method, path, query, as == null ? Map.of() : RouteFixture.bearer(as), body);
  }

  private Answer submit(Game game, Token as, String body) {
    return call("POST", scores(game), null, as, body);
  }

  private Answer submitWithToken(Game game, Token session, Token addScore, String body) {
    Map<String, String> headers = new HashMap<>();
    if (session != null) {
      headers.putAll(RouteFixture.bearer(session));
    }
    headers.put("X-Add-Score-Token", addScore.secret());
    return fixture.call("POST", scores(game), null, headers, body);
  }

  private void assertError(Answer answer, int status, String code) {
    assertEquals(status, answer.status, answer.body.toString());
    assertEquals(code, answer.json().get("code").getAsString());
  }

  private static List<String> names(JsonArray scores) {
    List<String> names = new ArrayList<>();
    scores.forEach(score -> names.add(score.getAsJsonObject().get("player-name").getAsString()));
    return names;
  }

  private Token shareOf(Game game) {
    return fixture.addAddScore(game.id(), game.name());
  }

  // --- list ---

  @Test
  void listsTheRankedScoresToThePublic() {
    store.seed(snake, hilde.id(), "Hilde", 300, EARLY);
    store.seed(snake, null, "Zed", 400, EARLY);
    store.seed(snake, null, "Early", 300, EARLY.minusSeconds(60));

    Answer answer = call("GET", scores(snake), null, null, null);

    assertEquals(200, answer.status);
    JsonArray list = answer.array();
    assertEquals(List.of("Zed", "Early", "Hilde"), names(list));
    JsonObject first = list.get(0).getAsJsonObject();
    assertEquals(2, first.get("id").getAsLong());
    assertEquals(snake.id(), first.get("game-id").getAsLong());
    assertEquals("Snake", first.get("game-name").getAsString());
    assertTrue(first.get("player-id").isJsonNull());
    assertEquals(400, first.get("score").getAsLong());
    assertEquals(1, first.get("rank").getAsInt());
    assertEquals(2, list.get(1).getAsJsonObject().get("rank").getAsInt());
    assertEquals(3, list.get(2).getAsJsonObject().get("rank").getAsInt());
    assertEquals(hilde.id(), list.get(2).getAsJsonObject().get("player-id").getAsLong());
    assertTrue(first.get("deletion-time").isJsonNull());
    assertTrue(first.get("achievement-time").getAsString().matches("\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d\\.\\d{3}Z"),
        first.get("achievement-time").getAsString());
    assertTrue(first.get("creation-time").getAsString().matches("\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d\\.\\d{3}Z"),
        first.get("creation-time").getAsString());
  }

  @Test
  void limitDefaultsToTheScoreCountOfTheGame() {
    Game small = store.addGame(hilde, "Small", null, 3);
    for (int score = 1; score <= 3; score++) {
      store.seed(small, null, "P" + score, score, EARLY);
    }
    for (int score = 1; score <= 5; score++) {
      store.seed(snake, null, "S" + score, score, EARLY);
    }

    assertEquals(3, call("GET", scores(small), null, null, null).array().size());
    assertEquals(5, call("GET", scores(snake), null, null, null).array().size());
    assertEquals(List.of("S5", "S4"), names(call("GET", scores(snake), "limit=2", null, null).array()));
    assertEquals(5, call("GET", scores(snake), "limit=1000", null, null).array().size());
  }

  @Test
  void rejectsALimitOutsideOneToAThousand() {
    for (String query : List.of("limit=0", "limit=1001", "limit=abc", "limit=-1", "limit=")) {
      assertError(call("GET", scores(snake), query, null, null), 400, "invalid-parameter");
    }
  }

  @Test
  void theListSkipsRecycledScores() {
    store.seed(snake, null, "Kept", 100, EARLY);
    store.seed(snake, null, "Gone", 900, EARLY).deleted = RouteFixture.START;

    assertEquals(List.of("Kept"), names(call("GET", scores(snake), null, null, null).array()));
  }

  @Test
  void theListOfAnUnknownOrRecycledGameIsUnknown() {
    Game recycled = store.addGame(hilde, "Old", RouteFixture.START, 25);

    assertError(call("GET", "/api/games/99/scores", null, null, null), 404, "unknown-game");
    assertError(call("GET", scores(recycled), null, null, null), 404, "unknown-game");
    assertError(call("GET", scores(recycled), null, hildeSession, null), 404, "unknown-game");
    assertError(call("GET", "/api/games/abc/scores", null, null, null), 400, "invalid-identifier");
  }

  // --- submit ---

  @Test
  void theOwnerSubmitsAScoreAsThemselvesWithTheAccountNameByDefault() {
    Answer answer = submit(snake, hildeSession, "{\"score\": 400}");

    assertEquals(201, answer.status, answer.body.toString());
    JsonObject score = answer.json();
    assertEquals(hilde.id(), score.get("player-id").getAsLong());
    assertEquals("Hilde Jansen", score.get("player-name").getAsString());
    assertEquals(400, score.get("score").getAsLong());
    assertEquals(1, score.get("rank").getAsInt());
    assertEquals("Snake", score.get("game-name").getAsString());
    assertEquals(snake.id(), score.get("game-id").getAsLong());
    assertTrue(score.get("deletion-time").isJsonNull());
    assertEquals("/api/games/" + snake.id() + "/scores/" + score.get("id").getAsLong(), answer.headers.get("Location"));
    assertEquals(List.of(), notifier.events, "an owner is not told about their own score");
  }

  @Test
  void aSubmittedPlayerNameReplacesTheAccountName() {
    Answer answer = submit(snake, hildeSession, "{\"score\": 5, \"player-name\": \"  Hi  \"}");

    assertEquals(201, answer.status);
    assertEquals("Hi", answer.json().get("player-name").getAsString());
  }

  @Test
  void aTokenHolderSubmitsWithoutAnAccountAndNeedsAName() {
    Token share = shareOf(snake);

    Answer ok = submit(snake, share, "{\"score\": 250, \"player-name\": \"Nora\"}");
    Answer missing = submit(snake, share, "{\"score\": 250}");

    assertEquals(201, ok.status, ok.body.toString());
    assertTrue(ok.json().get("player-id").isJsonNull());
    assertEquals("Nora", ok.json().get("player-name").getAsString());
    assertError(missing, 400, "invalid-body");
    assertEquals(List.of("submitted:" + hilde.id() + ":Snake:Nora:250:1"), notifier.events);
  }

  @Test
  void aSignedInUserSubmitsThroughASharingLinkAsThemselves() {
    Token share = shareOf(snake);

    Answer answer = submitWithToken(snake, ottoSession, share, "{\"score\": 70}");

    assertEquals(201, answer.status, answer.body.toString());
    assertEquals(otto.id(), answer.json().get("player-id").getAsLong());
    assertEquals("Otto", answer.json().get("player-name").getAsString());
    assertEquals(List.of("submitted:" + hilde.id() + ":Snake:Otto:70:1"), notifier.events);
  }

  @Test
  void anAdminWhoIsNotTheOwnerSubmitsWithoutATokenAndTheOwnerIsTold() {
    Answer answer = submit(snake, adminSession, "{\"score\": 9}");

    assertEquals(201, answer.status);
    assertEquals(admin.id(), answer.json().get("player-id").getAsLong());
    assertEquals(1, notifier.events.size());
  }

  @Test
  void rejectsASubmissionWithoutTheRightCredentials() {
    Token other = shareOf(tetris);
    String body = "{\"score\": 5, \"player-name\": \"Nora\"}";

    assertError(submit(snake, null, body), 401, "unauthorized");
    assertError(submit(snake, ottoSession, "{\"score\": 5}"), 403, "forbidden");
    assertError(submitWithToken(snake, ottoSession, other, "{\"score\": 5}"), 403, "forbidden");
    assertError(submit(snake, other, body), 403, "forbidden");
    assertError(call("POST", scores(snake), null, null, body), 401, "unauthorized");
    assertEquals(List.of(), store.live(snake.id()));
    assertEquals(List.of(), notifier.events);
  }

  @Test
  void anUnknownSharingTokenIsUnauthorized() {
    Answer answer = fixture.call("POST", scores(snake), null, Map.of("X-Add-Score-Token", "nope"),
        "{\"score\": 5, \"player-name\": \"Nora\"}");

    assertError(answer, 401, "unauthorized");
  }

  @Test
  void aScoreThatDoesNotPlaceAnswersAcceptedAndStoresNothing() {
    Game small = store.addGame(hilde, "Small", null, 3);
    store.seed(small, null, "A", 30, EARLY);
    store.seed(small, null, "B", 20, EARLY);
    store.seed(small, null, "C", 10, EARLY);
    Token share = shareOf(small);

    Answer answer = submit(small, share, "{\"score\": 5, \"player-name\": \"Late\"}");

    assertEquals(202, answer.status, answer.body.toString());
    JsonObject body = answer.json();
    assertEquals("ignored", body.get("status").getAsString());
    assertEquals(4, body.get("rank").getAsInt());
    assertEquals(3, body.get("score-count").getAsInt());
    assertEquals(3, store.live(small.id()).size());
    assertEquals(List.of(), notifier.events);
  }

  @Test
  void aScoreThatTiesTheLowestKeptScoreAndIsNotEarlierDoesNotPlace() {
    Game small = store.addGame(hilde, "Small", null, 3);
    store.seed(small, null, "A", 30, EARLY);
    store.seed(small, null, "B", 20, EARLY);
    store.seed(small, null, "C", 10, EARLY);

    Answer answer = submit(small, shareOf(small), "{\"score\": 10, \"player-name\": \"Tie\"}");

    assertEquals(202, answer.status);
    assertEquals(4, answer.json().get("rank").getAsInt());
  }

  @Test
  void aPlacedScorePushesTheLowestOutForGood() {
    Game small = store.addGame(hilde, "Small", null, 3);
    store.seed(small, null, "A", 30, EARLY);
    store.seed(small, null, "B", 20, EARLY);
    store.seed(small, null, "C", 10, EARLY);

    Answer answer = submit(small, shareOf(small), "{\"score\": 25, \"player-name\": \"New\"}");

    assertEquals(201, answer.status);
    assertEquals(2, answer.json().get("rank").getAsInt());
    assertEquals(List.of("A", "New", "B"), names(call("GET", scores(small), null, null, null).array()));
  }

  @Test
  void validatesTheSubmissionBody() {
    Token share = shareOf(snake);
    String longName = "x".repeat(251);
    List<String> bad = List.of("{}", "{\"player-name\": \"A\"}", "{\"score\": \"5\", \"player-name\": \"A\"}",
        "{\"score\": 1.5, \"player-name\": \"A\"}", "{\"score\": null, \"player-name\": \"A\"}",
        "{\"score\": 9007199254740992, \"player-name\": \"A\"}", "{\"score\": -9007199254740992, \"player-name\": \"A\"}",
        "{\"score\": 5, \"player-name\": \"\"}", "{\"score\": 5, \"player-name\": \"   \"}",
        "{\"score\": 5, \"player-name\": 7}", "{\"score\": 5, \"player-name\": \"" + longName + "\"}",
        "{\"score\": 5, \"player-name\": \"A\", \"extra\": 1}",
        "{\"score\": 5, \"player-name\": \"A\", \"achievement-time\": \"yesterday\"}",
        "{\"score\": 5, \"player-name\": \"A\", \"achievement-time\": 5}",
        "{\"score\": 5, \"player-name\": \"A\", \"achievement-time\": \"2026-11-24T10:15:00\"}", "[]", "nope", "");

    for (String body : bad) {
      assertError(submit(snake, share, body), 400, "invalid-body");
    }
    assertEquals(List.of(), store.live(snake.id()));
  }

  @Test
  void acceptsTheEdgesOfTheScoreRange() {
    Token share = shareOf(snake);

    assertEquals(201, submit(snake, share, "{\"score\": 9007199254740991, \"player-name\": \"Max\"}").status);
    assertEquals(201, submit(snake, share, "{\"score\": -9007199254740991, \"player-name\": \"Min\"}").status);
    assertEquals(201, submit(snake, share, "{\"score\": 0, \"player-name\": \"Zero\"}").status);
    assertEquals(201, submit(snake, share, "{\"score\": 12.0, \"player-name\": \"Whole\"}").status);
  }

  @Test
  void achievementTimeDefaultsToNowClampsToNowAndAcceptsOffsets() {
    Token share = shareOf(snake);
    String name = "\"player-name\": \"A\"";

    Answer none = submit(snake, share, "{\"score\": 1, " + name + "}");
    Answer future = submit(snake, share, "{\"score\": 2, " + name + ", \"achievement-time\": \"2030-01-01T00:00:00Z\"}");
    Answer offset = submit(snake, share,
        "{\"score\": 3, " + name + ", \"achievement-time\": \"2026-12-01T09:00:00+02:00\"}");
    Answer nullTime = submit(snake, share, "{\"score\": 4, " + name + ", \"achievement-time\": null}");

    assertEquals("2026-12-01T10:00:00.000Z", none.json().get("achievement-time").getAsString());
    assertEquals("2026-12-01T10:00:00.000Z", future.json().get("achievement-time").getAsString());
    assertEquals("2026-12-01T07:00:00.000Z", offset.json().get("achievement-time").getAsString());
    assertEquals("2026-12-01T10:00:00.000Z", nullTime.json().get("achievement-time").getAsString());
  }

  @Test
  void aSubmissionToAnUnknownOrRecycledGameIsUnknown() {
    Game recycled = store.addGame(hilde, "Old", RouteFixture.START, 25);
    String body = "{\"score\": 5, \"player-name\": \"A\"}";

    assertError(submit(recycled, hildeSession, body), 404, "unknown-game");
    assertError(submit(recycled, shareOf(recycled), body), 404, "unknown-game");
    assertError(call("POST", "/api/games/99/scores", null, hildeSession, body), 404, "unknown-game");
  }

  @Test
  void aFailingNotificationDoesNotFailTheSubmission() {
    notifier.failing = true;

    Answer answer = submit(snake, shareOf(snake), "{\"score\": 5, \"player-name\": \"A\"}");

    assertEquals(201, answer.status);
  }

  // --- get ---

  @Test
  void getsAScoreWithItsCurrentRankForAnyone() {
    store.seed(snake, null, "Top", 500, EARLY);
    FakeScoreStore.Row second = store.seed(snake, hilde.id(), "Hilde", 300, EARLY);

    Answer answer = call("GET", scores(snake) + "/" + second.id, null, null, null);

    assertEquals(200, answer.status);
    assertEquals(2, answer.json().get("rank").getAsInt());
    assertEquals("Hilde", answer.json().get("player-name").getAsString());
    assertEquals("Snake", answer.json().get("game-name").getAsString());
  }

  @Test
  void anUnknownScoreOrOneOfAnotherGameIsUnknown() {
    FakeScoreStore.Row row = store.seed(tetris, null, "T", 5, EARLY);

    assertError(call("GET", scores(snake) + "/" + row.id, null, null, null), 404, "unknown-score");
    assertError(call("GET", scores(snake) + "/99", null, null, null), 404, "unknown-score");
    assertError(call("GET", "/api/games/99/scores/1", null, null, null), 404, "unknown-game");
    assertError(call("GET", scores(snake) + "/abc", null, null, null), 400, "invalid-identifier");
  }

  @Test
  void aRecycledScoreIsVisibleToItsOwnerAndAdminsOnly() {
    FakeScoreStore.Row row = store.seed(snake, null, "Bin", 5, EARLY);
    row.deleted = RouteFixture.START;
    String path = scores(snake) + "/" + row.id;

    assertError(call("GET", path, null, null, null), 404, "unknown-score");
    assertError(call("GET", path, null, ottoSession, null), 404, "unknown-score");
    for (Token token : List.of(hildeSession, adminSession)) {
      Answer answer = call("GET", path, null, token, null);
      assertEquals(200, answer.status);
      assertTrue(answer.json().get("rank").isJsonNull());
      assertEquals("2026-12-01T10:00:00Z", answer.json().get("deletion-time").getAsString());
    }
  }

  @Test
  void aScoreOfARecycledGameIsVisibleToItsOwnerAndAdminsOnly() {
    Game recycled = store.addGame(hilde, "Old", RouteFixture.START, 25);
    FakeScoreStore.Row row = store.seed(recycled, null, "Old", 5, EARLY);
    String path = scores(recycled) + "/" + row.id;

    assertError(call("GET", path, null, null, null), 404, "unknown-game");
    assertError(call("GET", path, null, ottoSession, null), 404, "unknown-game");
    assertEquals(200, call("GET", path, null, hildeSession, null).status);
    assertEquals(200, call("GET", path, null, adminSession, null).status);
  }

  // --- delete ---

  @Test
  void theOwnerMovesAScoreToTheRecycleBinAndLowerScoresMoveUp() {
    FakeScoreStore.Row top = store.seed(snake, otto.id(), "Otto", 500, EARLY);
    store.seed(snake, null, "Low", 100, EARLY);

    Answer answer = call("DELETE", scores(snake) + "/" + top.id, null, hildeSession, null);

    assertEquals(200, answer.status, answer.body.toString());
    assertTrue(answer.json().get("rank").isJsonNull());
    assertEquals("2026-12-01T10:00:00Z", answer.json().get("deletion-time").getAsString());
    assertEquals(top.id, answer.json().get("id").getAsLong());
    assertEquals(List.of("Low"), names(call("GET", scores(snake), null, null, null).array()));
    assertEquals(List.of("removed:" + otto.id() + ":Snake:500"), notifier.events);
  }

  @Test
  void anAdminMovesAScoreToTheRecycleBin() {
    FakeScoreStore.Row row = store.seed(snake, null, "Anon", 5, EARLY);

    Answer answer = call("DELETE", scores(snake) + "/" + row.id, null, adminSession, null);

    assertEquals(200, answer.status);
    assertEquals(List.of(), notifier.events, "a token score has no player to tell");
  }

  @Test
  void deletingYourOwnScoreNotifiesNobody() {
    FakeScoreStore.Row row = store.seed(snake, hilde.id(), "Hilde", 5, EARLY);

    call("DELETE", scores(snake) + "/" + row.id, null, hildeSession, null);

    assertEquals(List.of(), notifier.events);
  }

  @Test
  void aFailingNotificationDoesNotFailTheDelete() {
    FakeScoreStore.Row row = store.seed(snake, otto.id(), "Otto", 5, EARLY);
    notifier.failing = true;

    assertEquals(200, call("DELETE", scores(snake) + "/" + row.id, null, hildeSession, null).status);
  }

  @Test
  void aPlayerDeletesTheirOwnScoreAndNotifiesNobody() {
    FakeScoreStore.Row own = store.seed(snake, otto.id(), "Otto", 500, EARLY);
    store.seed(snake, null, "Low", 100, EARLY);

    Answer answer = call("DELETE", scores(snake) + "/" + own.id, null, ottoSession, null);

    assertEquals(200, answer.status, answer.body.toString());
    assertTrue(answer.json().get("rank").isJsonNull());
    assertEquals("2026-12-01T10:00:00Z", answer.json().get("deletion-time").getAsString());
    assertEquals(List.of("Low"), names(call("GET", scores(snake), null, null, null).array()));
    assertEquals(List.of(), notifier.events);
  }

  @Test
  void deleteNeedsThePlayerTheOwnerOrAnAdmin() {
    FakeScoreStore.Row foreign = store.seed(snake, hilde.id(), "Hilde", 5, EARLY);
    FakeScoreStore.Row anonymous = store.seed(snake, null, "Anon", 5, EARLY);
    String foreignPath = scores(snake) + "/" + foreign.id;
    String anonPath = scores(snake) + "/" + anonymous.id;

    assertError(call("DELETE", foreignPath, null, null, null), 401, "unauthorized");
    assertError(call("DELETE", foreignPath, null, shareOf(snake), null), 401, "unauthorized");
    assertError(call("DELETE", foreignPath, null, ottoSession, null), 403, "forbidden");
    assertError(call("DELETE", anonPath, null, ottoSession, null), 403, "forbidden");
    assertEquals(2, store.live(snake.id()).size());
  }

  @Test
  void deleteAnswersTheErrorsOfItsEntry() {
    FakeScoreStore.Row row = store.seed(snake, null, "A", 5, EARLY);
    String path = scores(snake) + "/" + row.id;
    row.deleted = RouteFixture.START;

    assertError(call("DELETE", path, null, hildeSession, null), 409, "already-deleted");
    assertError(call("DELETE", scores(snake) + "/99", null, hildeSession, null), 404, "unknown-score");
    assertError(call("DELETE", "/api/games/99/scores/1", null, hildeSession, null), 404, "unknown-game");
    assertError(call("DELETE", scores(tetris) + "/" + row.id, null, ottoSession, null), 404, "unknown-score");
  }

  // --- restore ---

  @Test
  void restoreReturnsAScoreToItsEarlierPlace() {
    FakeScoreStore.Row top = store.seed(snake, null, "Top", 500, EARLY);
    store.seed(snake, null, "Low", 100, EARLY);
    top.deleted = RouteFixture.START;

    Answer answer = call("POST", scores(snake) + "/" + top.id + "/restore", null, hildeSession, null);

    assertEquals(200, answer.status, answer.body.toString());
    assertEquals(1, answer.json().get("rank").getAsInt());
    assertTrue(answer.json().get("deletion-time").isJsonNull());
    assertEquals(List.of("Top", "Low"), names(call("GET", scores(snake), null, null, null).array()));
  }

  @Test
  void aRestorePushesTheLowestScoreOutForGood() {
    Game small = store.addGame(hilde, "Small", null, 3);
    FakeScoreStore.Row best = store.seed(small, null, "Best", 99, EARLY);
    best.deleted = RouteFixture.START;
    store.seed(small, null, "A", 30, EARLY);
    store.seed(small, null, "B", 20, EARLY);
    store.seed(small, null, "C", 10, EARLY);

    Answer answer = call("POST", scores(small) + "/" + best.id + "/restore", null, hildeSession, null);

    assertEquals(200, answer.status);
    assertEquals(List.of("Best", "A", "B"), names(call("GET", scores(small), null, null, null).array()));
  }

  @Test
  void aRestoreThatNoLongerPlacesAnswersConflictAndLeavesTheScoreDeleted() {
    Game small = store.addGame(hilde, "Small", null, 3);
    FakeScoreStore.Row old = store.seed(small, null, "Old", 5, EARLY);
    old.deleted = RouteFixture.START;
    store.seed(small, null, "A", 30, EARLY);
    store.seed(small, null, "B", 20, EARLY);
    store.seed(small, null, "C", 10, EARLY);

    Answer answer = call("POST", scores(small) + "/" + old.id + "/restore", null, hildeSession, null);

    assertError(answer, 409, "does-not-place");
    assertNotNull(old.deleted);
    assertEquals(3, store.live(small.id()).size());
    assertEquals(200, call("GET", scores(small) + "/" + old.id, null, hildeSession, null).status);
  }

  @Test
  void restoreAnswersTheErrorsOfItsEntry() {
    FakeScoreStore.Row kept = store.seed(snake, null, "A", 5, EARLY);
    Game recycled = store.addGame(hilde, "Old", RouteFixture.START, 25);
    FakeScoreStore.Row inRecycled = store.seed(recycled, null, "B", 5, EARLY);
    inRecycled.deleted = RouteFixture.START;

    assertError(call("POST", scores(snake) + "/" + kept.id + "/restore", null, hildeSession, null), 409, "not-deleted");
    assertError(call("POST", scores(snake) + "/99/restore", null, hildeSession, null), 404, "unknown-score");
    assertError(call("POST", "/api/games/99/scores/1/restore", null, hildeSession, null), 404, "unknown-game");
    assertError(call("POST", scores(recycled) + "/" + inRecycled.id + "/restore", null, hildeSession, null), 409,
        "game-deleted");
  }

  @Test
  void restoreNeedsTheDeletingPlayerTheOwnerOrAnAdmin() {
    FakeScoreStore.Row row = store.seed(snake, null, "A", 5, EARLY);
    row.deleted = RouteFixture.START;
    String path = scores(snake) + "/" + row.id + "/restore";

    assertError(call("POST", path, null, null, null), 401, "unauthorized");
    assertError(call("POST", path, null, shareOf(snake), null), 401, "unauthorized");
    assertError(call("POST", path, null, ottoSession, null), 403, "forbidden");
    assertEquals(200, call("POST", path, null, adminSession, null).status);
  }

  @Test
  void aPlayerRestoresAndReadsAScoreTheyDeletedThemselves() {
    FakeScoreStore.Row own = store.seed(snake, otto.id(), "Otto", 500, EARLY);
    store.seed(snake, null, "Low", 100, EARLY);
    String path = scores(snake) + "/" + own.id;

    assertEquals(200, call("DELETE", path, null, ottoSession, null).status);
    Answer recycled = call("GET", path, null, ottoSession, null);
    assertEquals(200, recycled.status, recycled.body.toString());
    assertTrue(recycled.json().get("rank").isJsonNull());

    Answer restored = call("POST", path + "/restore", null, ottoSession, null);
    assertEquals(200, restored.status, restored.body.toString());
    assertEquals(1, restored.json().get("rank").getAsInt());
    assertTrue(restored.json().get("deletion-time").isJsonNull());
  }

  @Test
  void aPlayerCannotRestoreAScoreDeletedByTheOwnerOrAnAdmin() {
    FakeScoreStore.Row byOwner = store.seed(snake, otto.id(), "Otto", 500, EARLY);
    FakeScoreStore.Row byAdmin = store.seed(snake, otto.id(), "Otto", 400, EARLY);
    assertEquals(200, call("DELETE", scores(snake) + "/" + byOwner.id, null, hildeSession, null).status);
    assertEquals(200, call("DELETE", scores(snake) + "/" + byAdmin.id, null, adminSession, null).status);

    assertError(call("POST", scores(snake) + "/" + byOwner.id + "/restore", null, ottoSession, null), 403, "forbidden");
    assertError(call("POST", scores(snake) + "/" + byAdmin.id + "/restore", null, ottoSession, null), 403, "forbidden");
    assertError(call("GET", scores(snake) + "/" + byOwner.id, null, ottoSession, null), 404, "unknown-score");
    assertEquals(200, call("POST", scores(snake) + "/" + byOwner.id + "/restore", null, hildeSession, null).status);
    assertEquals(200, call("POST", scores(snake) + "/" + byAdmin.id + "/restore", null, adminSession, null).status);
  }

  @Test
  void theOwnerAndAdminCanRestoreAScoreDeletedByItsPlayer() {
    FakeScoreStore.Row first = store.seed(snake, otto.id(), "Otto", 500, EARLY);
    FakeScoreStore.Row second = store.seed(snake, otto.id(), "Otto", 400, EARLY);
    assertEquals(200, call("DELETE", scores(snake) + "/" + first.id, null, ottoSession, null).status);
    assertEquals(200, call("DELETE", scores(snake) + "/" + second.id, null, ottoSession, null).status);

    assertEquals(200, call("POST", scores(snake) + "/" + first.id + "/restore", null, hildeSession, null).status);
    assertEquals(200, call("POST", scores(snake) + "/" + second.id + "/restore", null, adminSession, null).status);
  }

  // --- scores of a user ---

  private void seedOtto() {
    store.seed(snake, otto.id(), "Otto", 100, EARLY);
    store.seed(snake, null, "Other", 500, EARLY);
    store.seed(snake, otto.id(), "Otto", 300, EARLY);
    store.seed(tetris, otto.id(), "Otto", 50, EARLY);
    store.seed(tetris, hilde.id(), "Hilde", 70, EARLY);
  }

  @Test
  void aUserListsTheirOwnScoresGroupedByGameThenByRank() {
    seedOtto();

    Answer byId = call("GET", "/api/users/" + otto.id() + "/scores", null, ottoSession, null);
    Answer me = call("GET", "/api/users/me/scores", null, ottoSession, null);

    assertEquals(200, byId.status, byId.body.toString());
    assertEquals(byId.body.toString(), me.body.toString());
    JsonArray list = byId.array();
    assertEquals(3, list.size());
    assertEquals("Snake", list.get(0).getAsJsonObject().get("game-name").getAsString());
    assertEquals(2, list.get(0).getAsJsonObject().get("rank").getAsInt());
    assertEquals(300, list.get(0).getAsJsonObject().get("score").getAsLong());
    assertEquals(3, list.get(1).getAsJsonObject().get("rank").getAsInt());
    assertEquals("Tetris", list.get(2).getAsJsonObject().get("game-name").getAsString());
    assertEquals(2, list.get(2).getAsJsonObject().get("rank").getAsInt());
  }

  @Test
  void theScoresOfAUserSkipRecycledScoresAndScoresOfRecycledGames() {
    seedOtto();
    store.seed(snake, otto.id(), "Otto", 999, EARLY).deleted = RouteFixture.START;
    Game recycled = store.addGame(hilde, "Old", RouteFixture.START, 25);
    store.seed(recycled, otto.id(), "Otto", 1, EARLY);

    Answer answer = call("GET", "/api/users/me/scores", null, ottoSession, null);

    assertEquals(3, answer.array().size());
  }

  @Test
  void anAdminListsTheScoresOfAnyUser() {
    seedOtto();

    assertEquals(3, call("GET", "/api/users/" + otto.id() + "/scores", null, adminSession, null).array().size());
    assertError(call("GET", "/api/users/99/scores", null, adminSession, null), 404, "unknown-user");
  }

  @Test
  void theScoresOfAUserNeedThatUserOrAnAdmin() {
    seedOtto();

    assertError(call("GET", "/api/users/" + otto.id() + "/scores", null, null, null), 401, "unauthorized");
    assertError(call("GET", "/api/users/me/scores", null, null, null), 401, "unauthorized");
    assertError(call("GET", "/api/users/" + otto.id() + "/scores", null, hildeSession, null), 403, "forbidden");
    assertError(call("GET", "/api/users/abc/scores", null, adminSession, null), 400, "invalid-identifier");
  }

  @Test
  void theScoresOfAUserPage() {
    for (int score = 1; score <= 5; score++) {
      store.seed(snake, otto.id(), "Otto", score * 10L, EARLY);
    }
    String path = "/api/users/me/scores";

    JsonObject first = call("GET", path, "page=first&page-size=2", ottoSession, null).json();
    assertEquals(List.of("Otto", "Otto"), names(first.getAsJsonArray("elements")));
    assertEquals(50, first.getAsJsonArray("elements").get(0).getAsJsonObject().get("score").getAsLong());
    assertEquals(2, first.get("page-size").getAsInt());
    assertTrue(first.get("start-bookmark").isJsonNull());
    String end = first.get("end-bookmark").getAsString();

    JsonObject second = call("GET", path, "page=next&page-size=2&page-bookmark=" + end, ottoSession, null).json();
    assertEquals(30, second.getAsJsonArray("elements").get(0).getAsJsonObject().get("score").getAsLong());
    assertEquals(20, second.getAsJsonArray("elements").get(1).getAsJsonObject().get("score").getAsLong());
    assertFalse(second.get("start-bookmark").isJsonNull());
    assertFalse(second.get("end-bookmark").isJsonNull());

    JsonObject third = call("GET", path, "page=next&page-size=2&page-bookmark="
        + second.get("end-bookmark").getAsString(), ottoSession, null).json();
    assertEquals(1, third.getAsJsonArray("elements").size());
    assertEquals(10, third.getAsJsonArray("elements").get(0).getAsJsonObject().get("score").getAsLong());
    assertTrue(third.get("end-bookmark").isJsonNull());

    JsonObject back = call("GET", path, "page=prev&page-size=2&page-bookmark="
        + third.get("start-bookmark").getAsString(), ottoSession, null).json();
    assertEquals(30, back.getAsJsonArray("elements").get(0).getAsJsonObject().get("score").getAsLong());
    assertEquals(20, back.getAsJsonArray("elements").get(1).getAsJsonObject().get("score").getAsLong());

    JsonObject last = call("GET", path, "page=last&page-size=2", ottoSession, null).json();
    assertEquals(2, last.getAsJsonArray("elements").size());
    assertEquals(20, last.getAsJsonArray("elements").get(0).getAsJsonObject().get("score").getAsLong());
    assertEquals(10, last.getAsJsonArray("elements").get(1).getAsJsonObject().get("score").getAsLong());
    assertTrue(last.get("end-bookmark").isJsonNull());
    assertFalse(last.get("start-bookmark").isJsonNull());
  }

  @Test
  void aBookmarkThatNamesNoScoreOfTheUserIsRejected() {
    seedOtto();

    assertError(call("GET", "/api/users/me/scores", "page=next&page-bookmark=aWQ6OTk5", ottoSession, null), 400,
        "invalid-parameter");
    assertError(call("GET", "/api/users/me/scores", "page=next", ottoSession, null), 400, "invalid-parameter");
    assertError(call("GET", "/api/users/me/scores", "page=first&page-size=201", ottoSession, null), 400,
        "invalid-parameter");
  }

  // --- registration ---

  @Test
  void registersTheSixRoutes() {
    List<String> routes = new ArrayList<>();
    fixture.router.describe().forEach(route -> routes.add(route.getAsJsonObject().get("method").getAsString() + " "
        + route.getAsJsonObject().get("uri-pattern").getAsString()));

    assertTrue(routes.containsAll(List.of("GET /api/games/{{game-id}}/scores", "POST /api/games/{{game-id}}/scores",
        "GET /api/games/{{game-id}}/scores/{{score-id}}", "DELETE /api/games/{{game-id}}/scores/{{score-id}}",
        "POST /api/games/{{game-id}}/scores/{{score-id}}/restore", "GET /api/users/{{user-id}}/scores")), routes.toString());
  }
}
