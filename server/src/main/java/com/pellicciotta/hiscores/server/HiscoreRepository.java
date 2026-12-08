package com.pellicciotta.hiscores.server;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * Stores and ranks the scores of games in MariaDB.
 *
 * <p>Ordering and retention follow {@link ScoreRanking}. Every change runs in a transaction that first locks the
 * game row, so concurrent submissions to one game apply one after another and never leave more than
 * {@code hiscore-count} scores. Soft-deleted scores neither rank nor count against the cutoff.</p>
 */
public final class HiscoreRepository {
  /** The smallest cutoff a game may have. */
  public static final int MIN_HISCORE_COUNT = 3;

  /** The largest cutoff a game may have. */
  public static final int MAX_HISCORE_COUNT = 1000;

  private static final String ORDER_BY =
      "ORDER BY `score` DESC, `achievement-time` ASC, `creation-time` ASC, `id` ASC";

  private final ConnectionSource source;

  /**
   * Creates a repository.
   *
   * @param source opens the connections the repository uses
   */
  public HiscoreRepository(ConnectionSource source) {
    this.source = source;
  }

  /** Signals that a game does not exist or was deleted. */
  public static final class GameNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param gameId the missing game
     */
    public GameNotFoundException(long gameId) {
      super("no game with id " + gameId);
    }
  }

  /** Signals that a database operation failed. */
  public static final class RepositoryException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param cause the database failure
     */
    public RepositoryException(SQLException cause) {
      super("database operation failed: " + cause.getMessage(), cause);
    }
  }

  /**
   * Submits a score. The score is stored when its rank lies within the game's cutoff; storing it removes the scores
   * that fall beyond the cutoff.
   *
   * @param gameId the target game
   * @param playerId the authenticated submitter, or {@code null}
   * @param playerName the displayed player name
   * @param score the score value
   * @param achievementTime when the score was achieved; truncated to milliseconds
   * @return whether the score was stored, and its rank
   * @throws GameNotFoundException when the game does not exist
   * @throws RepositoryException when the database fails
   */
  public AddScoreResult addScore(long gameId, Long playerId, String playerName, long score, Instant achievementTime) {
    Instant achieved = achievementTime.truncatedTo(ChronoUnit.MILLIS);
    Instant created = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    return inTransaction(connection -> {
      int hiscoreCount = lockGame(connection, gameId);
      int rank = rankOf(connection, gameId, score, achieved, created);
      if (!ScoreRanking.qualifies(rank, hiscoreCount)) {
        return new AddScoreResult(false, rank, null);
      }
      long id = insert(connection, gameId, playerId, playerName, score, achieved, created);
      prune(connection, gameId, hiscoreCount);
      return new AddScoreResult(true, rank, id);
    });
  }

  /**
   * Changes a game's cutoff and removes the scores that fall beyond a lowered one.
   *
   * @param gameId the game
   * @param hiscoreCount the new cutoff, from {@value #MIN_HISCORE_COUNT} to {@value #MAX_HISCORE_COUNT}
   * @return the number of scores removed
   * @throws IllegalArgumentException when the cutoff is out of range
   * @throws GameNotFoundException when the game does not exist
   * @throws RepositoryException when the database fails
   */
  public int setHiscoreCount(long gameId, int hiscoreCount) {
    if (hiscoreCount < MIN_HISCORE_COUNT || hiscoreCount > MAX_HISCORE_COUNT) {
      throw new IllegalArgumentException(
          "hiscore-count must be from " + MIN_HISCORE_COUNT + " to " + MAX_HISCORE_COUNT + ": " + hiscoreCount);
    }
    return inTransaction(connection -> {
      lockGame(connection, gameId);
      try (PreparedStatement statement =
          connection.prepareStatement("UPDATE `games` SET `hiscore-count` = ? WHERE `id` = ?")) {
        statement.setInt(1, hiscoreCount);
        statement.setLong(2, gameId);
        statement.executeUpdate();
      }
      return prune(connection, gameId, hiscoreCount);
    });
  }

  /**
   * Lists the best scores of a game.
   *
   * @param gameId the game
   * @param limit the maximum number of scores to return
   * @return the scores, best first; empty for an unknown game
   * @throws RepositoryException when the database fails
   */
  public List<ScoreEntry> topScores(long gameId, int limit) {
    String sql = "SELECT `id`, `game-id`, `player-id`, `player-name`, `score`, `achievement-time`, `creation-time` "
        + "FROM `scores` WHERE `game-id` = ? AND `deletion-time` IS NULL " + ORDER_BY + " LIMIT ?";
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, gameId);
      statement.setInt(2, limit);
      List<ScoreEntry> entries = new ArrayList<>();
      try (ResultSet rows = statement.executeQuery()) {
        while (rows.next()) {
          long playerId = rows.getLong("player-id");
          Long player = rows.wasNull() ? null : playerId;
          entries.add(new ScoreEntry(rows.getLong("id"), rows.getLong("game-id"), player, rows.getString("player-name"),
              rows.getLong("score"), rows.getTimestamp("achievement-time", utc()).toInstant(),
              rows.getTimestamp("creation-time", utc()).toInstant()));
        }
      }
      return entries;
    }
    catch (SQLException e) {
      throw new RepositoryException(e);
    }
  }

  @FunctionalInterface
  private interface Work<T> {
    T run(Connection connection) throws SQLException;
  }

  private <T> T inTransaction(Work<T> work) {
    try (Connection connection = source.open()) {
      connection.setAutoCommit(false);
      try {
        T result = work.run(connection);
        connection.commit();
        return result;
      }
      catch (SQLException | RuntimeException e) {
        connection.rollback();
        throw e;
      }
    }
    catch (SQLException e) {
      throw new RepositoryException(e);
    }
  }

  private static Calendar utc() {
    return Calendar.getInstance(TimeZone.getTimeZone("UTC"));
  }

  private static int lockGame(Connection connection, long gameId) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement(
        "SELECT `hiscore-count` FROM `games` WHERE `id` = ? AND `deletion-time` IS NULL FOR UPDATE")) {
      statement.setLong(1, gameId);
      try (ResultSet rows = statement.executeQuery()) {
        if (!rows.next()) {
          throw new GameNotFoundException(gameId);
        }
        return rows.getInt(1);
      }
    }
  }

  private static int rankOf(Connection connection, long gameId, long score, Instant achieved, Instant created)
      throws SQLException {
    String sql = "SELECT COUNT(*) FROM `scores` WHERE `game-id` = ? AND `deletion-time` IS NULL AND (`score` > ? "
        + "OR (`score` = ? AND (`achievement-time` < ? OR (`achievement-time` = ? AND `creation-time` <= ?))))";
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, gameId);
      statement.setLong(2, score);
      statement.setLong(3, score);
      statement.setTimestamp(4, Timestamp.from(achieved), utc());
      statement.setTimestamp(5, Timestamp.from(achieved), utc());
      statement.setTimestamp(6, Timestamp.from(created), utc());
      try (ResultSet rows = statement.executeQuery()) {
        rows.next();
        return rows.getInt(1) + 1;
      }
    }
  }

  private static long insert(Connection connection, long gameId, Long playerId, String playerName, long score,
      Instant achieved, Instant created) throws SQLException {
    String sql = "INSERT INTO `scores` (`game-id`, `player-id`, `player-name`, `score`, `achievement-time`, "
        + "`creation-time`) VALUES (?, ?, ?, ?, ?, ?)";
    try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
      statement.setLong(1, gameId);
      if (playerId == null) {
        statement.setNull(2, Types.BIGINT);
      }
      else {
        statement.setLong(2, playerId);
      }
      statement.setString(3, playerName);
      statement.setLong(4, score);
      statement.setTimestamp(5, Timestamp.from(achieved), utc());
      statement.setTimestamp(6, Timestamp.from(created), utc());
      statement.executeUpdate();
      try (ResultSet keys = statement.getGeneratedKeys()) {
        keys.next();
        return keys.getLong(1);
      }
    }
  }

  /** Deletes the scores ranked beyond the cutoff and returns how many it deleted. */
  private static int prune(Connection connection, long gameId, int hiscoreCount) throws SQLException {
    List<Long> excess = new ArrayList<>();
    String select = "SELECT `id` FROM `scores` WHERE `game-id` = ? AND `deletion-time` IS NULL " + ORDER_BY
        + " LIMIT 9223372036854775807 OFFSET ?";
    try (PreparedStatement statement = connection.prepareStatement(select)) {
      statement.setLong(1, gameId);
      statement.setInt(2, hiscoreCount);
      try (ResultSet rows = statement.executeQuery()) {
        while (rows.next()) {
          excess.add(rows.getLong(1));
        }
      }
    }
    try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `scores` WHERE `id` = ?")) {
      for (Long id : excess) {
        statement.setLong(1, id);
        statement.addBatch();
      }
      if (!excess.isEmpty()) {
        statement.executeBatch();
      }
    }
    return excess.size();
  }
}
