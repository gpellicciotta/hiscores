package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.GameRepository.Game;
import com.pellicciotta.hiscores.server.HiscoreRepository.PurgeResult;
import com.pellicciotta.hiscores.server.HiscoreRepository.ScoreDetail;
import com.pellicciotta.hiscores.server.RouteFixture.Answer;
import com.pellicciotta.hiscores.server.ScoreRoutesTest.FakeNotifier;
import com.pellicciotta.hiscores.server.ScoreRoutesTest.FakeScoreStore;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.UserRepository.User;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RecycleBinRoutesTest {
  /** The recycle bin of the games and scores of a {@link FakeScoreStore}, with the rules of {@link HiscoreRepository}. */
  static final class FakeBinStore implements RecycleBinRoutes.Store {
    private final FakeScoreStore scores;

    FakeBinStore(FakeScoreStore scores) {
      this.scores = scores;
    }

    @Override
    public Optional<Game> findGame(long id) {
      return scores.findGame(id);
    }

    @Override
    public Optional<ScoreDetail> findScore(long scoreId) {
      return scores.rows.stream().filter(row -> row.id == scoreId).findFirst()
          .flatMap(row -> scores.findScore(row.gameId, scoreId));
    }

    @Override
    public List<Game> deletedGames(long ownerId) {
      return scores.games.stream().filter(game -> game.ownerId() == ownerId && game.deletionTime() != null).toList();
    }

    @Override
    public List<ScoreDetail> deletedScores(long ownerId) {
      List<ScoreDetail> found = new ArrayList<>();
      for (FakeScoreStore.Row row : scores.rows) {
        Game game = scores.findGame(row.gameId).orElseThrow();
        if (row.deleted != null && game.ownerId() == ownerId && game.deletionTime() == null) {
          found.add(scores.findScore(row.gameId, row.id).orElseThrow());
        }
      }
      return found;
    }

    @Override
    public int purgeGame(long gameId) {
      Game game = scores.findGame(gameId).filter(found -> found.deletionTime() != null)
          .orElseThrow(() -> new HiscoreRepository.GameNotFoundException(gameId));
      int removed = (int) scores.rows.stream().filter(row -> row.gameId == gameId).count();
      scores.rows.removeIf(row -> row.gameId == gameId);
      scores.games.remove(game);
      return removed;
    }

    @Override
    public void purgeScore(long scoreId) {
      FakeScoreStore.Row row = scores.rows.stream().filter(found -> found.id == scoreId && found.deleted != null)
          .findFirst().orElseThrow(() -> new HiscoreRepository.ScoreNotFoundException(scoreId));
      scores.rows.remove(row);
    }

    @Override
    public PurgeResult emptyRecycleBin(long ownerId, Instant before) {
      int games = 0;
      int removedScores = 0;
      for (Game game : deletedGames(ownerId)) {
        if (game.deletionTime().isBefore(before)) {
          removedScores += purgeGame(game.id());
          games++;
        }
      }
      for (ScoreDetail score : deletedScores(ownerId)) {
        if (score.deletionTime().isBefore(before)) {
          purgeScore(score.id());
          removedScores++;
        }
      }
      return new PurgeResult(games, removedScores);
    }
  }

  private static final Instant EARLY = RouteFixture.START.minus(Duration.ofHours(5));
  private static final Instant LONG_AGO = RouteFixture.START.minus(Duration.ofDays(3));

  private RouteFixture fixture;
  private FakeScoreStore store;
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
    new ScoreRoutes(store, new FakeNotifier(), fixture.clock).register(fixture.router);
    new RecycleBinRoutes(new FakeBinStore(store), fixture.clock).register(fixture.router);
    admin = fixture.addUser("Ada Admin", "ada@example.com", true);
    hilde = fixture.addUser("Hilde Jansen", "hilde@example.com", false);
    otto = fixture.addUser("Otto", "otto@example.com", false);
    adminSession = fixture.addSession(admin, Duration.ofDays(30));
    hildeSession = fixture.addSession(hilde, Duration.ofDays(30));
    ottoSession = fixture.addSession(otto, Duration.ofDays(30));
    snake = store.addGame(hilde, "Snake", null, 25);
    tetris = store.addGame(otto, "Tetris", null, 25);
  }

  private Answer call(String method, String path, String query, Token as) {
    return fixture.call(method, path, query, as == null ? Map.of() : RouteFixture.bearer(as), null);
  }

  private Answer list(Token as) {
    return call("GET", "/api/recycle-bin", null, as);
  }

  private Answer empty(String query, Token as) {
    return call("DELETE", "/api/recycle-bin", query, as);
  }

  private void assertError(Answer answer, int status, String code) {
    assertEquals(status, answer.status, answer.body.toString());
    assertEquals(code, answer.json().get("code").getAsString());
  }

  private void assertPurged(Answer answer, int games, int scores) {
    assertEquals(200, answer.status, answer.body.toString());
    assertEquals(games, answer.json().get("games").getAsInt());
    assertEquals(scores, answer.json().get("scores").getAsInt());
  }

  /** Puts a game in the recycle bin, deleted at a time. */
  private Game binGame(User owner, String name, Instant deleted) {
    return store.addGame(owner, name, deleted, 25);
  }

  /** Seeds a score and puts it in the recycle bin, deleted at a time. */
  private FakeScoreStore.Row binScore(Game game, Long playerId, String playerName, long score, Instant deleted) {
    FakeScoreStore.Row row = store.seed(game, playerId, playerName, score, EARLY);
    row.deleted = deleted;
    return row;
  }

  // --- list ---

  @Test
  void listingNeedsASession() {
    assertError(list(null), 401, "unauthorized");
  }

  @Test
  void anEmptyBinListsNothing() {
    Answer answer = list(hildeSession);

    assertEquals(200, answer.status);
    assertEquals(0, answer.array().size());
  }

  @Test
  void listsTheDeletedGamesAndScoresTheCallerOwnsNewestFirst() {
    Game pong = binGame(hilde, "Pong", Instant.parse("2026-11-20T08:00:00Z"));
    FakeScoreStore.Row row = binScore(snake, null, "Hilde", 4200, Instant.parse("2026-11-24T10:20:00Z"));

    Answer answer = list(hildeSession);

    assertEquals(200, answer.status, answer.body.toString());
    JsonArray entries = answer.array();
    assertEquals(2, entries.size());
    JsonObject first = entries.get(0).getAsJsonObject();
    assertEquals("score", first.get("type").getAsString());
    assertEquals(row.id, first.get("id").getAsLong());
    assertEquals(snake.id(), first.get("game-id").getAsLong());
    assertEquals("Hilde · 4,200 in Snake", first.get("description").getAsString());
    assertEquals("2026-11-24T10:20:00Z", first.get("deletion-time").getAsString());
    assertEquals("2026-12-24T10:20:00Z", first.get("purge-time").getAsString());
    JsonObject second = entries.get(1).getAsJsonObject();
    assertEquals("game", second.get("type").getAsString());
    assertEquals(pong.id(), second.get("id").getAsLong());
    assertEquals(pong.id(), second.get("game-id").getAsLong());
    assertEquals("Pong", second.get("description").getAsString());
    assertEquals("2026-11-20T08:00:00Z", second.get("deletion-time").getAsString());
    assertEquals("2026-12-20T08:00:00Z", second.get("purge-time").getAsString());
  }

  @Test
  void leavesOutItemsOfOtherOwnersAndLiveItems() {
    binGame(otto, "Pong", EARLY);
    binScore(tetris, null, "Anon", 10, EARLY);
    store.seed(snake, null, "Live", 5, EARLY);

    assertEquals(0, list(hildeSession).array().size());
    assertEquals(2, list(ottoSession).array().size());
  }

  @Test
  void anAdminSeesOnlyTheirOwnBin() {
    Game adminGame = store.addGame(admin, "Admin Game", EARLY, 25);
    binGame(hilde, "Pong", EARLY);
    binScore(snake, null, "Anon", 10, EARLY);

    JsonArray entries = list(adminSession).array();

    assertEquals(1, entries.size());
    assertEquals(adminGame.id(), entries.get(0).getAsJsonObject().get("id").getAsLong());
  }

  @Test
  void aScoreOfADeletedGameAppearsWithItsGameOnly() {
    Game pong = binGame(hilde, "Pong", EARLY);
    binScore(pong, null, "Anon", 10, EARLY);

    JsonArray entries = list(hildeSession).array();

    assertEquals(1, entries.size());
    assertEquals("game", entries.get(0).getAsJsonObject().get("type").getAsString());
  }

  // --- delete a game for good ---

  @Test
  void deletesAGameForGoodWithItsScores() {
    Game pong = binGame(hilde, "Pong", EARLY);
    store.seed(pong, null, "A", 1, EARLY);
    binScore(pong, null, "B", 2, EARLY);

    Answer answer = call("DELETE", "/api/recycle-bin/games/" + pong.id(), null, hildeSession);

    assertPurged(answer, 1, 2);
    assertTrue(store.findGame(pong.id()).isEmpty());
    assertTrue(store.rows.isEmpty());
    assertEquals(0, list(hildeSession).array().size());
  }

  @Test
  void deletingAGameForGoodNeedsASession() {
    Game pong = binGame(hilde, "Pong", EARLY);

    assertError(call("DELETE", "/api/recycle-bin/games/" + pong.id(), null, null), 401, "unauthorized");
    assertTrue(store.findGame(pong.id()).isPresent());
  }

  @Test
  void deletingAnUnknownGameForGoodAnswers404() {
    assertError(call("DELETE", "/api/recycle-bin/games/99", null, hildeSession), 404, "unknown-game");
  }

  @Test
  void deletingAGameForGoodRejectsABadIdentifier() {
    assertError(call("DELETE", "/api/recycle-bin/games/abc", null, hildeSession), 400, "invalid-identifier");
  }

  @Test
  void deletingAGameOfAnotherOwnerForGoodAnswers403WhenTheCallerCanSeeIt() {
    Answer live = call("DELETE", "/api/recycle-bin/games/" + tetris.id(), null, hildeSession);
    Game pong = binGame(otto, "Pong", EARLY);
    Answer adminAnswer = call("DELETE", "/api/recycle-bin/games/" + pong.id(), null, adminSession);

    assertError(live, 403, "forbidden");
    assertError(adminAnswer, 403, "forbidden");
    assertTrue(store.findGame(pong.id()).isPresent());
  }

  @Test
  void aDeletedGameOfAnotherOwnerIsUnknownToOrdinaryUsers() {
    Game pong = binGame(otto, "Pong", EARLY);

    assertError(call("DELETE", "/api/recycle-bin/games/" + pong.id(), null, hildeSession), 404, "unknown-game");
    assertTrue(store.findGame(pong.id()).isPresent());
  }

  @Test
  void aGameOutsideTheBinCannotBeDeletedForGood() {
    Answer answer = call("DELETE", "/api/recycle-bin/games/" + snake.id(), null, hildeSession);

    assertError(answer, 409, "not-deleted");
    assertTrue(store.findGame(snake.id()).isPresent());
  }

  // --- delete a score for good ---

  @Test
  void deletesAScoreForGood() {
    FakeScoreStore.Row row = binScore(snake, null, "Anon", 10, EARLY);
    FakeScoreStore.Row kept = store.seed(snake, null, "Kept", 20, EARLY);

    Answer answer = call("DELETE", "/api/recycle-bin/scores/" + row.id, null, hildeSession);

    assertPurged(answer, 0, 1);
    assertEquals(List.of(kept), store.rows);
  }

  @Test
  void deletesAScoreOfADeletedGameForGood() {
    Game pong = binGame(hilde, "Pong", EARLY);
    FakeScoreStore.Row row = binScore(pong, null, "Anon", 10, EARLY);

    assertPurged(call("DELETE", "/api/recycle-bin/scores/" + row.id, null, hildeSession), 0, 1);
  }

  @Test
  void deletingAScoreForGoodNeedsASession() {
    FakeScoreStore.Row row = binScore(snake, null, "Anon", 10, EARLY);

    assertError(call("DELETE", "/api/recycle-bin/scores/" + row.id, null, null), 401, "unauthorized");
    assertEquals(1, store.rows.size());
  }

  @Test
  void deletingAnUnknownScoreForGoodAnswers404() {
    assertError(call("DELETE", "/api/recycle-bin/scores/99", null, hildeSession), 404, "unknown-score");
  }

  @Test
  void deletingAScoreOfAnotherOwnersGameForGoodAnswers403WhenTheCallerCanSeeIt() {
    FakeScoreStore.Row live = store.seed(tetris, null, "Live", 10, EARLY);
    FakeScoreStore.Row binned = binScore(tetris, null, "Gone", 5, EARLY);

    assertError(call("DELETE", "/api/recycle-bin/scores/" + live.id, null, hildeSession), 403, "forbidden");
    assertError(call("DELETE", "/api/recycle-bin/scores/" + binned.id, null, adminSession), 403, "forbidden");
    assertEquals(2, store.rows.size());
  }

  @Test
  void aDeletedScoreOfAnotherOwnersGameIsUnknownToOrdinaryUsers() {
    FakeScoreStore.Row binned = binScore(tetris, null, "Gone", 5, EARLY);

    assertError(call("DELETE", "/api/recycle-bin/scores/" + binned.id, null, hildeSession), 404, "unknown-score");
    assertEquals(1, store.rows.size());
  }

  @Test
  void aScoreOutsideTheBinCannotBeDeletedForGood() {
    FakeScoreStore.Row live = store.seed(snake, null, "Live", 10, EARLY);

    assertError(call("DELETE", "/api/recycle-bin/scores/" + live.id, null, hildeSession), 409, "not-deleted");
    assertEquals(1, store.rows.size());
  }

  // --- empty the bin ---

  @Test
  void emptyingTheBinNeedsASession() {
    binGame(hilde, "Pong", EARLY);

    assertError(empty(null, null), 401, "unauthorized");
    assertEquals(1, list(hildeSession).array().size());
  }

  @Test
  void emptyingDeletesEveryEntryOfTheCallerAndNothingOfOthers() {
    Game pong = binGame(hilde, "Pong", EARLY);
    store.seed(pong, null, "A", 1, EARLY);
    binScore(snake, null, "B", 2, EARLY);
    Game others = binGame(otto, "Others", EARLY);
    FakeScoreStore.Row othersScore = binScore(tetris, null, "C", 3, EARLY);
    FakeScoreStore.Row live = store.seed(snake, null, "Live", 4, EARLY);

    Answer answer = empty(null, hildeSession);

    assertPurged(answer, 1, 2);
    assertTrue(store.findGame(others.id()).isPresent());
    assertTrue(store.rows.containsAll(List.of(othersScore, live)));
    assertEquals(2, store.rows.size());
    assertEquals(0, list(hildeSession).array().size());
    assertEquals(2, list(ottoSession).array().size());
  }

  @Test
  void aRepeatedEmptyReturnsZeroCounts() {
    binGame(hilde, "Pong", EARLY);

    assertPurged(empty(null, hildeSession), 1, 0);
    assertPurged(empty(null, hildeSession), 0, 0);
  }

  @Test
  void emptyingKeepsEntriesDeletedAtOrAfterBefore() {
    binGame(hilde, "Old Game", LONG_AGO);
    Game recent = binGame(hilde, "Recent Game", EARLY);
    binScore(snake, null, "Old", 1, LONG_AGO);
    FakeScoreStore.Row recentScore = binScore(snake, null, "Recent", 2, EARLY);

    Answer answer = empty("before=" + LONG_AGO.plusSeconds(1), hildeSession);

    assertPurged(answer, 1, 1);
    assertTrue(store.findGame(recent.id()).isPresent());
    assertEquals(List.of(recentScore), store.rows);
  }

  @Test
  void beforeIsExclusiveAndAcceptsAnyUtcOffset() {
    Game game = binGame(hilde, "Pong", Instant.parse("2026-11-24T10:00:00Z"));

    assertPurged(empty("before=2026-11-24T10:00:00Z", hildeSession), 0, 0);
    assertTrue(store.findGame(game.id()).isPresent());
    assertPurged(empty("before=2026-11-24T12:00:01%2B02:00", hildeSession), 1, 0);
  }

  @Test
  void aLaterBeforeIsClampedToTheReceiveTime() {
    Game future = binGame(hilde, "Future", RouteFixture.START.plusSeconds(60));
    binGame(hilde, "Past", EARLY);

    Answer answer = empty("before=2030-01-01T00:00:00Z", hildeSession);

    assertPurged(answer, 1, 0);
    assertTrue(store.findGame(future.id()).isPresent());
  }

  @Test
  void aMalformedBeforeAnswers400() {
    binGame(hilde, "Pong", EARLY);

    assertError(empty("before=yesterday", hildeSession), 400, "invalid-parameter");
    assertError(empty("before=2026-11-24", hildeSession), 400, "invalid-parameter");
    assertError(empty("before=", hildeSession), 400, "invalid-parameter");
    assertEquals(1, list(hildeSession).array().size());
  }

  // --- the whole cycle ---

  @Test
  void deletesAScoreListsTheBinRestoresItAndEmptiesTheBin() {
    FakeScoreStore.Row row = store.seed(snake, hilde.id(), "Hilde", 4200, EARLY);
    FakeScoreStore.Row other = store.seed(snake, null, "Anon", 100, EARLY);
    String scorePath = "/api/games/" + snake.id() + "/scores/" + row.id;

    assertEquals(200, call("DELETE", scorePath, null, hildeSession).status);
    assertEquals(1, list(hildeSession).array().size());

    assertEquals(200, call("POST", scorePath + "/restore", null, hildeSession).status);
    assertEquals(0, list(hildeSession).array().size());
    assertFalse(store.rows.stream().anyMatch(found -> found.deleted != null));

    assertEquals(200, call("DELETE", scorePath, null, hildeSession).status);
    fixture.clock.advance(Duration.ofMinutes(1));
    assertPurged(empty(null, hildeSession), 0, 1);
    assertEquals(List.of(other), store.rows);
    assertError(call("DELETE", "/api/recycle-bin/scores/" + row.id, null, hildeSession), 404, "unknown-score");
  }
}
