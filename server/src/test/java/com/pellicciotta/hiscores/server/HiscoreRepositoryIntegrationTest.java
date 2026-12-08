package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs against a MariaDB selected with HISCORES_TEST_DB_JDBC_URL; skipped when it is not set.
 * The test only adds rows with unique names, so it is safe on a shared development database.
 */
@Tag("slow")
class HiscoreRepositoryIntegrationTest {
  private static final Instant T0 = Instant.parse("2026-03-01T10:00:00Z");

  private ConnectionSource source;
  private HiscoreRepository repository;
  private long userId;

  @BeforeEach
  void setUp() throws SQLException {
    String url = System.getenv("HISCORES_TEST_DB_JDBC_URL");
    assumeTrue(url != null && !url.isBlank(), "HISCORES_TEST_DB_JDBC_URL is not set");
    source = ConnectionSource.jdbc(url, System.getenv().getOrDefault("HISCORES_TEST_DB_USER", "hiscores"),
        System.getenv("HISCORES_TEST_DB_PASSWORD"));
    try (Connection connection = source.open()) {
      new SchemaManager(connection).setup();
    }
    repository = new HiscoreRepository(source);
    userId = insertUser();
  }

  private long insertUser() throws SQLException {
    String unique = UUID.randomUUID().toString();
    return insert("INSERT INTO `users` (`name`, `email`) VALUES (?, ?)", "user-" + unique, unique + "@example.com");
  }

  private long insertGame(int scoreCount) throws SQLException {
    return insert("INSERT INTO `games` (`owner-user-id`, `name`, `score-count`) VALUES (?, ?, ?)", userId,
        "game-" + UUID.randomUUID(), scoreCount);
  }

  private long insert(String sql, Object... parameters) throws SQLException {
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
      for (int i = 0; i < parameters.length; i++) {
        statement.setObject(i + 1, parameters[i]);
      }
      statement.executeUpdate();
      try (ResultSet keys = statement.getGeneratedKeys()) {
        keys.next();
        return keys.getLong(1);
      }
    }
  }

  private List<Long> scoresOf(long gameId) {
    return repository.topScores(gameId, 1000).stream().map(ScoreEntry::score).toList();
  }

  @Test
  void schemaSetupIsIdempotentAndRecordsTheVersion() throws SQLException {
    try (Connection connection = source.open()) {
      new SchemaManager(connection).setup();
      new SchemaManager(connection).setup();
      try (Statement statement = connection.createStatement();
          ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM `versions` WHERE `version` = '"
              + Versions.getCodebaseVersion().getVersionString() + "' AND `deletion-time` IS NULL")) {
        rows.next();
        assertEquals(1, rows.getInt(1));
      }
    }
  }

  @Test
  void firstScoreRanksFirstAndIsStored() throws SQLException {
    long gameId = insertGame(3);
    AddScoreResult result = repository.addScore(gameId, userId, "Ada", 100, T0);
    assertTrue(result.stored());
    assertEquals(1, result.rank());
    assertEquals(List.of(100L), scoresOf(gameId));
    ScoreEntry entry = repository.topScores(gameId, 10).get(0);
    assertEquals("Ada", entry.playerName());
    assertEquals(userId, entry.playerId());
    assertEquals(T0, entry.achievementTime());
  }

  @Test
  void anonymousScoreHasNoPlayerId() throws SQLException {
    long gameId = insertGame(3);
    repository.addScore(gameId, null, "Anon", 5, T0);
    assertNull(repository.topScores(gameId, 10).get(0).playerId());
  }

  @Test
  void ranksByScoreDescendingThenOldestAchievement() throws SQLException {
    long gameId = insertGame(10);
    repository.addScore(gameId, null, "a", 50, T0.plusSeconds(10));
    assertEquals(1, repository.addScore(gameId, null, "b", 70, T0).rank());
    assertEquals(2, repository.addScore(gameId, null, "c", 50, T0).rank());
    assertEquals(3, repository.addScore(gameId, null, "d", 50, T0.plusSeconds(5)).rank());
    assertEquals(5, repository.addScore(gameId, null, "e", 50, T0.plusSeconds(99)).rank());
    assertEquals(List.of(70L, 50L, 50L, 50L, 50L), scoresOf(gameId));
    assertEquals(List.of("b", "c", "d", "a", "e"),
        repository.topScores(gameId, 10).stream().map(ScoreEntry::playerName).toList());
  }

  @Test
  void identicalScoreAndAchievementRanksAfterTheOlderRecord() throws SQLException {
    long gameId = insertGame(10);
    repository.addScore(gameId, null, "first", 10, T0);
    assertEquals(2, repository.addScore(gameId, null, "second", 10, T0).rank());
    assertEquals("first", repository.topScores(gameId, 10).get(0).playerName());
  }

  @Test
  void scoreBeyondTheCutoffIsNotStored() throws SQLException {
    long gameId = insertGame(3);
    for (int i = 1; i <= 3; i++) {
      repository.addScore(gameId, null, "p" + i, i * 10L, T0);
    }
    AddScoreResult result = repository.addScore(gameId, null, "low", 5, T0);
    assertFalse(result.stored());
    assertEquals(4, result.rank());
    assertEquals(List.of(30L, 20L, 10L), scoresOf(gameId));
  }

  @Test
  void tieWithTheLastScoreAtALaterTimeIsNotStored() throws SQLException {
    long gameId = insertGame(3);
    for (int i = 1; i <= 3; i++) {
      repository.addScore(gameId, null, "p" + i, i * 10L, T0);
    }
    assertFalse(repository.addScore(gameId, null, "late", 10, T0.plusSeconds(1)).stored());
    assertEquals(3, repository.topScores(gameId, 10).size());
  }

  @Test
  void tieWithTheLastScoreAtAnEarlierTimeDisplacesIt() throws SQLException {
    long gameId = insertGame(3);
    repository.addScore(gameId, null, "p3", 30, T0);
    repository.addScore(gameId, null, "p2", 20, T0);
    repository.addScore(gameId, null, "p1", 10, T0.plusSeconds(60));
    AddScoreResult result = repository.addScore(gameId, null, "early", 10, T0);
    assertTrue(result.stored());
    assertEquals(3, result.rank());
    assertEquals(List.of("p3", "p2", "early"),
        repository.topScores(gameId, 10).stream().map(ScoreEntry::playerName).toList());
  }

  @Test
  void betterScoreStoresAndPrunesTheLowestBeyondTheCutoff() throws SQLException {
    long gameId = insertGame(3);
    for (int i = 1; i <= 3; i++) {
      repository.addScore(gameId, null, "p" + i, i * 10L, T0);
    }
    AddScoreResult result = repository.addScore(gameId, null, "top", 40, T0);
    assertTrue(result.stored());
    assertEquals(1, result.rank());
    assertEquals(List.of(40L, 30L, 20L), scoresOf(gameId));
    assertEquals(3, countRows(gameId));
  }

  @Test
  void scoresOfOtherGamesAreUntouched() throws SQLException {
    long gameA = insertGame(3);
    long gameB = insertGame(3);
    for (int i = 1; i <= 4; i++) {
      repository.addScore(gameA, null, "a" + i, i, T0);
      repository.addScore(gameB, null, "b" + i, i * 100L, T0);
    }
    assertEquals(List.of(4L, 3L, 2L), scoresOf(gameA));
    assertEquals(List.of(400L, 300L, 200L), scoresOf(gameB));
  }

  @Test
  void newGamesStartAtRevisionOne() throws SQLException {
    long gameId = insertGame(10);
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement("SELECT `revision` FROM `games` WHERE `id` = ?")) {
      statement.setLong(1, gameId);
      try (ResultSet rows = statement.executeQuery()) {
        assertTrue(rows.next());
        assertEquals(1, rows.getInt(1));
      }
    }
  }

  @Test
  void loweringTheCutoffPrunesExcessScores() throws SQLException {
    long gameId = insertGame(10);
    for (int i = 1; i <= 6; i++) {
      repository.addScore(gameId, null, "p" + i, i * 10L, T0);
    }
    assertEquals(3, repository.setScoreCount(gameId, 3));
    assertEquals(List.of(60L, 50L, 40L), scoresOf(gameId));
    assertEquals(0, repository.setScoreCount(gameId, 3));
  }

  @Test
  void raisingTheCutoffKeepsAllScoresAndAdmitsMore() throws SQLException {
    long gameId = insertGame(3);
    for (int i = 1; i <= 3; i++) {
      repository.addScore(gameId, null, "p" + i, i * 10L, T0);
    }
    assertEquals(0, repository.setScoreCount(gameId, 5));
    assertTrue(repository.addScore(gameId, null, "low", 1, T0).stored());
    assertEquals(4, scoresOf(gameId).size());
  }

  @Test
  void invalidCutoffAndUnknownGameAreRejected() throws SQLException {
    long gameId = insertGame(3);
    assertThrows(IllegalArgumentException.class, () -> repository.setScoreCount(gameId, 2));
    assertThrows(IllegalArgumentException.class, () -> repository.setScoreCount(gameId, 1001));
    assertThrows(HiscoreRepository.GameNotFoundException.class, () -> repository.addScore(-1, null, "x", 1, T0));
    assertThrows(HiscoreRepository.GameNotFoundException.class, () -> repository.setScoreCount(-1, 5));
  }

  @Test
  void softDeletedScoresDoNotCountAgainstTheCutoff() throws SQLException {
    long gameId = insertGame(3);
    repository.addScore(gameId, null, "keep", 10, T0);
    AddScoreResult deleted = repository.addScore(gameId, null, "gone", 99, T0);
    try (Connection connection = source.open();
        PreparedStatement statement =
            connection.prepareStatement("UPDATE `scores` SET `deletion-time` = NOW() WHERE `id` = ?")) {
      statement.setLong(1, deleted.scoreId());
      statement.executeUpdate();
    }
    assertEquals(List.of(10L), scoresOf(gameId));
    assertEquals(1, repository.addScore(gameId, null, "new", 50, T0).rank());
  }

  @Test
  void concurrentSubmissionsNeverExceedTheCutoff() throws Exception {
    long gameId = insertGame(5);
    List<Thread> threads = new java.util.ArrayList<>();
    for (int i = 0; i < 12; i++) {
      long score = i + 1;
      Thread thread = new Thread(() -> {
        try {
          repository.addScore(gameId, null, "t" + score, score, T0);
        }
        catch (RuntimeException e) {
          throw new AssertionError(e);
        }
      });
      threads.add(thread);
      thread.start();
    }
    for (Thread thread : threads) {
      thread.join();
    }
    assertEquals(List.of(12L, 11L, 10L, 9L, 8L), scoresOf(gameId));
    assertEquals(5, countRows(gameId));
  }

  private Instant deletionTime(String table, long id) throws SQLException {
    try (Connection connection = source.open();
        PreparedStatement statement =
            connection.prepareStatement("SELECT `deletion-time` FROM `" + table + "` WHERE `id` = ?")) {
      statement.setLong(1, id);
      try (ResultSet rows = statement.executeQuery()) {
        assertTrue(rows.next(), table + " row " + id + " does not exist");
        java.sql.Timestamp time = rows.getTimestamp(1, java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")));
        return time == null ? null : time.toInstant();
      }
    }
  }

  private boolean exists(String table, long id) throws SQLException {
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM `" + table + "` WHERE `id` = ?")) {
      statement.setLong(1, id);
      try (ResultSet rows = statement.executeQuery()) {
        return rows.next();
      }
    }
  }

  private int revisionOf(long gameId) throws SQLException {
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement("SELECT `revision` FROM `games` WHERE `id` = ?")) {
      statement.setLong(1, gameId);
      try (ResultSet rows = statement.executeQuery()) {
        rows.next();
        return rows.getInt(1);
      }
    }
  }

  private void ageDeletion(String table, long id, int days) throws SQLException {
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(
            "UPDATE `" + table + "` SET `deletion-time` = TIMESTAMPADD(DAY, ?, UTC_TIMESTAMP()) WHERE `id` = ?")) {
      statement.setInt(1, -days);
      statement.setLong(2, id);
      statement.executeUpdate();
    }
  }

  private long insertAddScoreToken(long gameId) throws SQLException {
    return insert("INSERT INTO `tokens` (`type`, `user-id`, `data`) VALUES ('add-score', ?, ?)", userId,
        "{\"game-id\": " + gameId + "}");
  }

  private long addScoreId(long gameId, String name, long score, Instant achieved) {
    return repository.addScore(gameId, null, name, score, achieved).scoreId();
  }

  @Test
  void softDeletingAScoreHidesItAndFreesItsPlace() throws SQLException {
    long gameId = insertGame(3);
    long first = addScoreId(gameId, "a", 30, T0);
    addScoreId(gameId, "b", 20, T0);
    addScoreId(gameId, "c", 10, T0);
    repository.softDeleteScore(first);
    assertEquals(List.of(20L, 10L), scoresOf(gameId));
    assertNotNull(deletionTime("scores", first));
    assertEquals(3, repository.addScore(gameId, null, "d", 5, T0).rank());
    assertEquals(List.of(20L, 10L, 5L), scoresOf(gameId));
    assertEquals(4, countRows(gameId));
  }

  @Test
  void softDeletingAScoreTwiceOrAnUnknownScoreFails() throws SQLException {
    long gameId = insertGame(3);
    long id = addScoreId(gameId, "a", 30, T0);
    repository.softDeleteScore(id);
    assertThrows(HiscoreRepository.ScoreNotFoundException.class, () -> repository.softDeleteScore(id));
    assertThrows(HiscoreRepository.ScoreNotFoundException.class, () -> repository.softDeleteScore(-1));
  }

  @Test
  void restoringAScoreRanksItAgain() throws SQLException {
    long gameId = insertGame(5);
    addScoreId(gameId, "a", 50, T0);
    long middle = addScoreId(gameId, "b", 40, T0);
    addScoreId(gameId, "c", 30, T0);
    repository.softDeleteScore(middle);
    addScoreId(gameId, "d", 45, T0);
    HiscoreRepository.RestoreResult result = repository.restoreScore(middle);
    assertTrue(result.placed());
    assertEquals(3, result.rank());
    assertEquals(0, result.pruned());
    assertNull(deletionTime("scores", middle));
    assertEquals(List.of(50L, 45L, 40L, 30L), scoresOf(gameId));
  }

  @Test
  void restoringAScorePrunesTheLowestBeyondTheCutoff() throws SQLException {
    long gameId = insertGame(3);
    long best = addScoreId(gameId, "a", 40, T0);
    addScoreId(gameId, "b", 30, T0);
    addScoreId(gameId, "c", 20, T0);
    repository.softDeleteScore(best);
    addScoreId(gameId, "d", 10, T0);
    HiscoreRepository.RestoreResult result = repository.restoreScore(best);
    assertTrue(result.placed());
    assertEquals(1, result.rank());
    assertEquals(1, result.pruned());
    assertEquals(List.of(40L, 30L, 20L), scoresOf(gameId));
    assertEquals(3, countRows(gameId));
  }

  @Test
  void restoringAScoreThatNoLongerPlacesLeavesItDeleted() throws SQLException {
    long gameId = insertGame(3);
    long low = addScoreId(gameId, "low", 10, T0);
    repository.softDeleteScore(low);
    for (int i = 1; i <= 3; i++) {
      addScoreId(gameId, "p" + i, i * 100L, T0);
    }
    HiscoreRepository.RestoreResult result = repository.restoreScore(low);
    assertFalse(result.placed());
    assertEquals(4, result.rank());
    assertEquals(0, result.pruned());
    assertNotNull(deletionTime("scores", low));
    assertEquals(List.of(300L, 200L, 100L), scoresOf(gameId));
  }

  @Test
  void restoredScoreTiedWithTheLastKeepsItsOriginalOrder() throws SQLException {
    long gameId = insertGame(3);
    long early = addScoreId(gameId, "early", 10, T0);
    repository.softDeleteScore(early);
    addScoreId(gameId, "p3", 30, T0);
    addScoreId(gameId, "p2", 20, T0);
    addScoreId(gameId, "late", 10, T0.plusSeconds(60));
    HiscoreRepository.RestoreResult result = repository.restoreScore(early);
    assertTrue(result.placed());
    assertEquals(3, result.rank());
    assertEquals(1, result.pruned());
    assertEquals(List.of("p3", "p2", "early"),
        repository.topScores(gameId, 10).stream().map(ScoreEntry::playerName).toList());
  }

  @Test
  void restoringAScoreThatIsNotDeletedOrUnknownFails() throws SQLException {
    long gameId = insertGame(3);
    long id = addScoreId(gameId, "a", 30, T0);
    assertThrows(HiscoreRepository.ScoreNotFoundException.class, () -> repository.restoreScore(id));
    assertThrows(HiscoreRepository.ScoreNotFoundException.class, () -> repository.restoreScore(-1));
  }

  @Test
  void restoringAScoreOfADeletedGameFails() throws SQLException {
    long gameId = insertGame(3);
    long id = addScoreId(gameId, "a", 30, T0);
    repository.softDeleteScore(id);
    repository.softDeleteGame(gameId);
    assertThrows(HiscoreRepository.GameNotFoundException.class, () -> repository.restoreScore(id));
  }

  @Test
  void softDeletingAGameHidesItAndKeepsItsScoresAndTokens() throws SQLException {
    long gameId = insertGame(3);
    long scoreId = addScoreId(gameId, "a", 30, T0);
    long tokenId = insertAddScoreToken(gameId);
    int revision = revisionOf(gameId);
    repository.softDeleteGame(gameId);
    assertNotNull(deletionTime("games", gameId));
    assertEquals(revision + 1, revisionOf(gameId));
    assertNull(deletionTime("scores", scoreId));
    assertTrue(exists("tokens", tokenId));
    assertThrows(HiscoreRepository.GameNotFoundException.class, () -> repository.addScore(gameId, null, "x", 1, T0));
    assertThrows(HiscoreRepository.GameNotFoundException.class, () -> repository.softDeleteGame(gameId));
  }

  @Test
  void restoringAGameBringsItBackWithItsScores() throws SQLException {
    long gameId = insertGame(3);
    addScoreId(gameId, "a", 30, T0);
    repository.softDeleteGame(gameId);
    int revision = revisionOf(gameId);
    repository.restoreGame(gameId);
    assertNull(deletionTime("games", gameId));
    assertEquals(revision + 1, revisionOf(gameId));
    assertEquals(List.of(30L), scoresOf(gameId));
    assertTrue(repository.addScore(gameId, null, "b", 5, T0).stored());
    assertThrows(HiscoreRepository.GameNotFoundException.class, () -> repository.restoreGame(gameId));
    assertThrows(HiscoreRepository.GameNotFoundException.class, () -> repository.restoreGame(-1));
  }

  @Test
  void purgingAScoreDeletesOnlyARecycledScore() throws SQLException {
    long gameId = insertGame(3);
    long id = addScoreId(gameId, "a", 30, T0);
    assertThrows(HiscoreRepository.ScoreNotFoundException.class, () -> repository.purgeScore(id));
    repository.softDeleteScore(id);
    repository.purgeScore(id);
    assertFalse(exists("scores", id));
    assertThrows(HiscoreRepository.ScoreNotFoundException.class, () -> repository.purgeScore(id));
  }

  @Test
  void purgingAGameDeletesItsScoresAndAddScoreTokensOnly() throws SQLException {
    long gameId = insertGame(3);
    long otherGameId = insertGame(3);
    long scoreId = addScoreId(gameId, "a", 30, T0);
    long otherScoreId = addScoreId(otherGameId, "b", 30, T0);
    long tokenId = insertAddScoreToken(gameId);
    long otherTokenId = insertAddScoreToken(otherGameId);
    long sessionId = insert("INSERT INTO `tokens` (`type`, `user-id`, `data`) VALUES ('session', ?, ?)", userId,
        "{\"game-id\": " + gameId + "}");
    assertThrows(HiscoreRepository.GameNotFoundException.class, () -> repository.purgeGame(gameId));
    repository.softDeleteGame(gameId);
    repository.purgeGame(gameId);
    assertFalse(exists("games", gameId));
    assertFalse(exists("scores", scoreId));
    assertFalse(exists("tokens", tokenId));
    assertTrue(exists("scores", otherScoreId));
    assertTrue(exists("tokens", otherTokenId));
    assertTrue(exists("tokens", sessionId));
  }

  @Test
  void purgeExpiredDeletesOnlyItemsDeletedThirtyDaysAgo() throws SQLException {
    long gameId = insertGame(5);
    long oldScore = addScoreId(gameId, "old", 50, T0);
    long recentScore = addScoreId(gameId, "recent", 40, T0);
    long liveScore = addScoreId(gameId, "live", 30, T0);
    repository.softDeleteScore(oldScore);
    repository.softDeleteScore(recentScore);
    ageDeletion("scores", oldScore, 31);
    ageDeletion("scores", recentScore, 29);
    long oldGame = insertGame(3);
    long oldGameScore = addScoreId(oldGame, "x", 1, T0);
    long oldGameToken = insertAddScoreToken(oldGame);
    long recentGame = insertGame(3);
    repository.softDeleteGame(oldGame);
    repository.softDeleteGame(recentGame);
    ageDeletion("games", oldGame, 40);
    ageDeletion("games", recentGame, 1);
    HiscoreRepository.PurgeResult result = repository.purgeExpired(Instant.now());
    assertTrue(result.games() >= 1);
    assertTrue(result.scores() >= 2);
    assertFalse(exists("scores", oldScore));
    assertTrue(exists("scores", recentScore));
    assertTrue(exists("scores", liveScore));
    assertFalse(exists("games", oldGame));
    assertFalse(exists("scores", oldGameScore));
    assertFalse(exists("tokens", oldGameToken));
    assertTrue(exists("games", recentGame));
    assertTrue(exists("games", gameId));
  }

  @Test
  void purgeExpiredUsesTheGivenTimeAsNow() throws SQLException {
    long gameId = insertGame(3);
    long id = addScoreId(gameId, "a", 30, T0);
    repository.softDeleteScore(id);
    repository.purgeExpired(Instant.now().plus(HiscoreRepository.RETENTION).minusSeconds(3600));
    assertTrue(exists("scores", id));
    repository.purgeExpired(Instant.now().plus(HiscoreRepository.RETENTION).plusSeconds(3600));
    assertFalse(exists("scores", id));
  }

  @Test
  void findScoreReturnsTheRankOfAKeptScoreAndNoneForARecycledOne() throws SQLException {
    long gameId = insertGame(5);
    long best = addScoreId(gameId, "best", 90, T0);
    long second = addScoreId(gameId, "second", 50, T0);
    assertEquals(2, repository.findScore(gameId, second).orElseThrow().rank());
    assertEquals("second", repository.findScore(gameId, second).orElseThrow().playerName());
    assertNull(repository.findScore(gameId, second).orElseThrow().deletionTime());
    assertTrue(repository.findScore(gameId, second).orElseThrow().gameName().startsWith("game-"));
    repository.softDeleteScore(best);
    assertEquals(1, repository.findScore(gameId, second).orElseThrow().rank());
    HiscoreRepository.ScoreDetail recycled = repository.findScore(gameId, best).orElseThrow();
    assertNull(recycled.rank());
    assertNotNull(recycled.deletionTime());
    assertTrue(repository.findScore(gameId + 1_000_000, best).isEmpty());
    assertTrue(repository.findScore(gameId, best + 1_000_000).isEmpty());
  }

  @Test
  void scoresOfUserListsKeptScoresByGameNameThenRank() throws SQLException {
    long first = insertGame(5);
    long second = insertGame(5);
    repository.addScore(first, null, "other", 500, T0);
    repository.addScore(first, userId, "mine", 100, T0);
    repository.addScore(second, userId, "mine", 70, T0);
    long recycled = addScoreId(second, "mine", 60, T0);
    repository.softDeleteScore(recycled);
    List<HiscoreRepository.ScoreDetail> scores = repository.scoresOfUser(userId);
    assertEquals(2, scores.size());
    assertEquals(List.of(first, second).stream().sorted(java.util.Comparator.comparing(this::nameOf)).toList(),
        scores.stream().map(HiscoreRepository.ScoreDetail::gameId).toList());
    HiscoreRepository.ScoreDetail inFirst =
        scores.stream().filter(score -> score.gameId() == first).findFirst().orElseThrow();
    assertEquals(2, inFirst.rank());
    assertEquals(100, inFirst.score());
    assertEquals(1, scores.stream().filter(score -> score.gameId() == second).findFirst().orElseThrow().rank());
  }

  @Test
  void scoresOfUserSkipsGamesInTheRecycleBin() throws SQLException {
    long gameId = insertGame(5);
    repository.addScore(gameId, userId, "mine", 100, T0);
    repository.softDeleteGame(gameId);
    assertTrue(repository.scoresOfUser(userId).isEmpty());
  }

  @Test
  void listsTheRecycledGamesAndScoresOfOneOwner() throws SQLException {
    long gameId = insertGame(5);
    long recycledScore = addScoreId(gameId, "gone", 50, T0);
    addScoreId(gameId, "kept", 40, T0);
    long recycledGame = insertGame(3);
    long scoreOfRecycledGame = addScoreId(recycledGame, "x", 1, T0);
    repository.softDeleteScore(recycledScore);
    repository.softDeleteScore(scoreOfRecycledGame);
    repository.softDeleteGame(recycledGame);
    GameRepository games = new GameRepository(source);

    assertEquals(List.of(recycledGame), games.deletedGames(userId).stream().map(GameRepository.Game::id).toList());
    assertEquals(List.of(recycledScore),
        repository.deletedScores(userId).stream().map(HiscoreRepository.ScoreDetail::id).toList());
    assertNull(repository.deletedScores(userId).get(0).rank());
    assertTrue(games.deletedGames(insertUser()).isEmpty());
    assertTrue(repository.deletedScores(insertUser()).isEmpty());
  }

  @Test
  void findsAScoreByIdWithoutItsGame() throws SQLException {
    long gameId = insertGame(5);
    long kept = addScoreId(gameId, "kept", 40, T0);
    long recycled = addScoreId(gameId, "gone", 30, T0);
    repository.softDeleteScore(recycled);

    assertEquals(gameId, repository.findScore(kept).orElseThrow().gameId());
    assertEquals(1, repository.findScore(kept).orElseThrow().rank());
    assertNotNull(repository.findScore(recycled).orElseThrow().deletionTime());
    assertTrue(repository.findScore(-1).isEmpty());
  }

  @Test
  void purgingAGameReportsHowManyScoresWentWithIt() throws SQLException {
    long gameId = insertGame(5);
    addScoreId(gameId, "a", 30, T0);
    addScoreId(gameId, "b", 20, T0);
    repository.softDeleteGame(gameId);

    assertEquals(2, repository.purgeGame(gameId));
  }

  @Test
  void emptyingTheBinDeletesTheEntriesOfOneOwnerDeletedBeforeTheCutoff() throws SQLException {
    long oldGame = insertGame(3);
    long oldGameScore = addScoreId(oldGame, "x", 1, T0);
    long oldGameToken = insertAddScoreToken(oldGame);
    long recentGame = insertGame(3);
    long liveGame = insertGame(5);
    long oldScore = addScoreId(liveGame, "old", 50, T0);
    long recentScore = addScoreId(liveGame, "recent", 40, T0);
    long liveScore = addScoreId(liveGame, "live", 30, T0);
    repository.softDeleteGame(oldGame);
    repository.softDeleteGame(recentGame);
    repository.softDeleteScore(oldScore);
    repository.softDeleteScore(recentScore);
    ageDeletion("games", oldGame, 3);
    ageDeletion("scores", oldScore, 3);
    long otherUser = insertUser();
    long othersGame = insert("INSERT INTO `games` (`owner-user-id`, `name`, `score-count`, `deletion-time`) "
        + "VALUES (?, ?, 3, ?)", otherUser, "game-" + UUID.randomUUID(), java.sql.Timestamp.from(T0));

    Instant yesterday = Instant.now().minusSeconds(86_400);
    HiscoreRepository.PurgeResult result = repository.emptyRecycleBin(userId, yesterday);

    assertEquals(new HiscoreRepository.PurgeResult(1, 2), result);
    assertFalse(exists("games", oldGame));
    assertFalse(exists("scores", oldGameScore));
    assertFalse(exists("tokens", oldGameToken));
    assertFalse(exists("scores", oldScore));
    assertTrue(exists("games", recentGame));
    assertTrue(exists("scores", recentScore));
    assertTrue(exists("scores", liveScore));
    assertTrue(exists("games", othersGame));
    assertEquals(new HiscoreRepository.PurgeResult(0, 0), repository.emptyRecycleBin(userId, yesterday));
    assertEquals(new HiscoreRepository.PurgeResult(1, 1),
        repository.emptyRecycleBin(userId, Instant.now().plusSeconds(60)));
  }

  private String nameOf(long gameId) {
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement("SELECT `name` FROM `games` WHERE `id` = ?")) {
      statement.setLong(1, gameId);
      try (ResultSet rows = statement.executeQuery()) {
        rows.next();
        return rows.getString(1);
      }
    }
    catch (SQLException e) {
      throw new IllegalStateException(e);
    }
  }

  private int countRows(long gameId) throws SQLException {
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM `scores` WHERE `game-id` = ?")) {
      statement.setLong(1, gameId);
      try (ResultSet rows = statement.executeQuery()) {
        rows.next();
        return rows.getInt(1);
      }
    }
  }
}
