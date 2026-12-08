package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
      SchemaInstaller.install(connection);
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
  void schemaInstallIsIdempotentAndRecordsTheVersion() throws SQLException {
    try (Connection connection = source.open()) {
      SchemaInstaller.install(connection);
      SchemaInstaller.install(connection);
      try (Statement statement = connection.createStatement();
          ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM `versions` WHERE `version` = '"
              + SchemaInstaller.SCHEMA_VERSION + "'")) {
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
