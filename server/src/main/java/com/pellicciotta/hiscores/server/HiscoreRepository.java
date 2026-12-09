package com.pellicciotta.hiscores.server;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Optional;
import java.util.TimeZone;

/**
 * Stores and ranks the scores of games in MariaDB.
 *
 * <p>Ordering and retention follow {@link ScoreRanking}. Every change runs in a transaction that first locks the
 * game row, so concurrent submissions to one game apply one after another and never leave more than
 * {@code score-count} scores. Soft-deleted scores neither rank nor count against the cutoff.</p>
 *
 * <p>Deleting a game or a score moves it to the recycle bin by setting its {@code deletion-time}. Restoring takes it
 * out again, and purging deletes it for good, which {@link #purgeExpired} does once an item has been in the bin for
 * {@link #RETENTION}.</p>
 */
public final class HiscoreRepository {
  /** The smallest cutoff a game may have. */
  public static final int MIN_SCORE_COUNT = 3;

  /** The largest cutoff a game may have. */
  public static final int MAX_SCORE_COUNT = 1000;

  /** How long an item stays in the recycle bin before it is deleted for good. */
  public static final Duration RETENTION = Duration.ofDays(30);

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

  /** Signals that a score does not exist, or is not in the state the operation needs. */
  public static final class ScoreNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param scoreId the missing score
     */
    public ScoreNotFoundException(long scoreId) {
      super("no matching score with id " + scoreId);
    }
  }

  /**
   * The outcome of restoring a score.
   *
   * @param placed {@code true} when the score ranks within the game's cutoff and was restored
   * @param rank the 1-based rank the score takes, or would take when it was not restored
   * @param pruned the number of lower scores that restoring it deleted for good
   */
  public record RestoreResult(boolean placed, int rank, int pruned) {
  }

  /**
   * A stored score with the name of its game and its current rank.
   *
   * @param id the score identifier
   * @param gameId the game the score belongs to
   * @param gameName the name of the game
   * @param playerId the authenticated submitter, or {@code null} for an anonymous score
   * @param playerName the displayed player name
   * @param score the numeric score value
   * @param rank the 1-based rank among the scores that rank, or {@code null} while the score is in the recycle bin
   * @param achievementTime when the score was achieved, with millisecond precision
   * @param creationTime when the server recorded the score, with millisecond precision
   * @param deletionTime when the score moved to the recycle bin, or {@code null}
   * @param deletedByUserId the user who moved the score to the recycle bin, or {@code null}
   */
  public record ScoreDetail(long id, long gameId, String gameName, Long playerId, String playerName, long score,
      Integer rank, Instant achievementTime, Instant creationTime, Instant deletionTime, Long deletedByUserId) {
  }

  /**
   * The outcome of purging expired recycle bin items.
   *
   * @param games the number of games deleted for good
   * @param scores the number of scores deleted for good, including those of purged games
   */
  public record PurgeResult(int games, int scores) {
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
      int scoreCount = lockGame(connection, gameId);
      int rank = rankOf(connection, gameId, score, achieved, created);
      if (!ScoreRanking.qualifies(rank, scoreCount)) {
        return new AddScoreResult(false, rank, null);
      }
      long id = insert(connection, gameId, playerId, playerName, score, achieved, created);
      prune(connection, gameId, scoreCount);
      return new AddScoreResult(true, rank, id);
    });
  }

  /**
   * Changes a game's cutoff and removes the scores that fall beyond a lowered one.
   *
   * @param gameId the game
   * @param scoreCount the new cutoff, from {@value #MIN_SCORE_COUNT} to {@value #MAX_SCORE_COUNT}
   * @return the number of scores removed
   * @throws IllegalArgumentException when the cutoff is out of range
   * @throws GameNotFoundException when the game does not exist
   * @throws RepositoryException when the database fails
   */
  public int setScoreCount(long gameId, int scoreCount) {
    if (scoreCount < MIN_SCORE_COUNT || scoreCount > MAX_SCORE_COUNT) {
      throw new IllegalArgumentException(
          "score-count must be from " + MIN_SCORE_COUNT + " to " + MAX_SCORE_COUNT + ": " + scoreCount);
    }
    return inTransaction(connection -> {
      lockGame(connection, gameId);
      try (PreparedStatement statement =
          connection.prepareStatement("UPDATE `games` SET `score-count` = ? WHERE `id` = ?")) {
        statement.setInt(1, scoreCount);
        statement.setLong(2, gameId);
        statement.executeUpdate();
      }
      return prune(connection, gameId, scoreCount);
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

  /**
   * Finds one score of a game, whether or not it is in the recycle bin.
   *
   * @param gameId the game the score must belong to
   * @param scoreId the score
   * @return the score with its current rank, which is {@code null} in the recycle bin; empty when the game has no such
   *     score
   * @throws RepositoryException when the database fails
   */
  public Optional<ScoreDetail> findScore(long gameId, long scoreId) {
    return findScore(Long.valueOf(gameId), scoreId);
  }

  /**
   * Finds one score by its identifier alone, whether or not it or its game is in the recycle bin.
   *
   * @param scoreId the score
   * @return the score with its current rank, which is {@code null} in the recycle bin; empty when none has the
   *     identifier
   * @throws RepositoryException when the database fails
   */
  public Optional<ScoreDetail> findScore(long scoreId) {
    return findScore(null, scoreId);
  }

  private Optional<ScoreDetail> findScore(Long gameId, long scoreId) {
    String sql = "SELECT s.`id`, s.`game-id`, g.`name`, s.`player-id`, s.`player-name`, s.`score`, "
        + "s.`achievement-time`, s.`creation-time`, s.`deletion-time`, s.`deleted-by-user-id` FROM `scores` s "
        + "JOIN `games` g ON g.`id` = s.`game-id` WHERE s.`id` = ?" + (gameId == null ? "" : " AND s.`game-id` = ?");
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, scoreId);
      if (gameId != null) {
        statement.setLong(2, gameId);
      }
      try (ResultSet rows = statement.executeQuery()) {
        if (!rows.next()) {
          return Optional.empty();
        }
        Timestamp deleted = rows.getTimestamp("deletion-time", utc());
        Integer rank = deleted == null ? rankOfStored(connection, scoreId) : null;
        return Optional.of(detail(rows, rank, deleted));
      }
    }
    catch (SQLException e) {
      throw new RepositoryException(e);
    }
  }

  /**
   * Lists the scores that a user submitted and that are still kept: not pruned, not in the recycle bin, and not of a
   * game in the recycle bin.
   *
   * @param userId the submitter
   * @return the scores ordered by game name, then from the best rank to the worst
   * @throws RepositoryException when the database fails
   */
  public List<ScoreDetail> scoresOfUser(long userId) {
    String sql = "SELECT r.`id`, r.`game-id`, r.`game-name`, r.`player-id`, r.`player-name`, r.`score`, "
        + "r.`achievement-time`, r.`creation-time`, r.`deletion-time`, r.`deleted-by-user-id`, r.`score-rank` FROM ("
        + "SELECT s.`id`, s.`game-id`, g.`name` AS `game-name`, s.`player-id`, s.`player-name`, s.`score`, "
        + "s.`achievement-time`, s.`creation-time`, s.`deletion-time`, s.`deleted-by-user-id`, "
        + "ROW_NUMBER() OVER (PARTITION BY s.`game-id` "
        + "ORDER BY s.`score` DESC, s.`achievement-time` ASC, s.`creation-time` ASC, s.`id` ASC) AS `score-rank` "
        + "FROM `scores` s JOIN `games` g ON g.`id` = s.`game-id` "
        + "WHERE s.`deletion-time` IS NULL AND g.`deletion-time` IS NULL) r "
        + "WHERE r.`player-id` = ? ORDER BY r.`game-name` ASC, r.`score-rank` ASC";
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, userId);
      List<ScoreDetail> scores = new ArrayList<>();
      try (ResultSet rows = statement.executeQuery()) {
        while (rows.next()) {
          scores.add(detail(rows, rows.getInt("score-rank"), null));
        }
      }
      return scores;
    }
    catch (SQLException e) {
      throw new RepositoryException(e);
    }
  }

  /**
   * Lists the scores in the recycle bin that belong to live games of a user, or that the user submitted and deleted on
   * another owner's live game. Scores of a game that is itself in the recycle bin are left out, since they leave with
   * their game.
   *
   * @param userId the game owner or deleting player
   * @return the scores, newest deletion first, each without a rank
   * @throws RepositoryException when the database fails
   */
  public List<ScoreDetail> deletedScores(long userId) {
    String sql = "SELECT s.`id`, s.`game-id`, g.`name`, s.`player-id`, s.`player-name`, s.`score`, "
        + "s.`achievement-time`, s.`creation-time`, s.`deletion-time`, s.`deleted-by-user-id` FROM `scores` s "
        + "JOIN `games` g ON g.`id` = s.`game-id` WHERE g.`deletion-time` IS NULL AND s.`deletion-time` IS NOT NULL "
        + "AND (g.`owner-user-id` = ? OR (s.`player-id` = ? AND s.`deleted-by-user-id` = ?)) "
        + "ORDER BY s.`deletion-time` DESC, s.`id` DESC";
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, userId);
      statement.setLong(2, userId);
      statement.setLong(3, userId);
      List<ScoreDetail> scores = new ArrayList<>();
      try (ResultSet rows = statement.executeQuery()) {
        while (rows.next()) {
          scores.add(detail(rows, null, rows.getTimestamp("deletion-time", utc())));
        }
      }
      return scores;
    }
    catch (SQLException e) {
      throw new RepositoryException(e);
    }
  }

  private static ScoreDetail detail(ResultSet rows, Integer rank, Timestamp deleted) throws SQLException {
    long playerId = rows.getLong("player-id");
    Long player = rows.wasNull() ? null : playerId;
    long deletedById = rows.getLong("deleted-by-user-id");
    Long deletedBy = rows.wasNull() ? null : deletedById;
    String gameName = rows.getString(3);
    return new ScoreDetail(rows.getLong("id"), rows.getLong("game-id"), gameName, player, rows.getString("player-name"),
        rows.getLong("score"), rank, rows.getTimestamp("achievement-time", utc()).toInstant(),
        rows.getTimestamp("creation-time", utc()).toInstant(), deleted == null ? null : deleted.toInstant(), deletedBy);
  }

  /**
   * Moves a score to the recycle bin without recording a deleting user. The score stops ranking and counting, so a
   * lower score may take its place.
   *
   * @param scoreId the score
   * @throws ScoreNotFoundException when the score does not exist or is already in the recycle bin
   * @throws RepositoryException when the database fails
   */
  public void softDeleteScore(long scoreId) {
    softDeleteScore(scoreId, null);
  }

  /**
   * Moves a score to the recycle bin and records who deleted it. The score stops ranking and counting, so a lower
   * score may take its place.
   *
   * @param scoreId the score
   * @param deletedByUserId the user who deleted the score, or {@code null}
   * @throws ScoreNotFoundException when the score does not exist or is already in the recycle bin
   * @throws RepositoryException when the database fails
   */
  public void softDeleteScore(long scoreId, Long deletedByUserId) {
    inTransaction(connection -> {
      Long gameId = gameOfScore(connection, scoreId, false);
      if (gameId == null) {
        throw new ScoreNotFoundException(scoreId);
      }
      lockAnyGame(connection, gameId);
      try (PreparedStatement statement = connection.prepareStatement(
          "UPDATE `scores` SET `deletion-time` = ?, `deleted-by-user-id` = ? WHERE `id` = ? AND `deletion-time` IS NULL")) {
        statement.setTimestamp(1, Timestamp.from(now()), utc());
        if (deletedByUserId == null) {
          statement.setNull(2, Types.BIGINT);
        }
        else {
          statement.setLong(2, deletedByUserId);
        }
        statement.setLong(3, scoreId);
        if (statement.executeUpdate() == 0) {
          throw new ScoreNotFoundException(scoreId);
        }
      }
      return null;
    });
  }

  /**
   * Restores a score from the recycle bin. The score ranks again by the ordering rules; when that rank lies within the
   * game's cutoff it is restored and the scores beyond the cutoff are deleted for good. Otherwise it stays in the
   * recycle bin.
   *
   * @param scoreId the score
   * @return whether the score was restored, its rank, and how many scores restoring it pruned
   * @throws ScoreNotFoundException when the score does not exist or is not in the recycle bin
   * @throws GameNotFoundException when the score's game is in the recycle bin
   * @throws RepositoryException when the database fails
   */
  public RestoreResult restoreScore(long scoreId) {
    return inTransaction(connection -> {
      Long gameId = gameOfScore(connection, scoreId, true);
      if (gameId == null) {
        throw new ScoreNotFoundException(scoreId);
      }
      int scoreCount = lockGame(connection, gameId);
      if (gameOfScore(connection, scoreId, true) == null) {
        throw new ScoreNotFoundException(scoreId);
      }
      int rank = rankOfStored(connection, scoreId);
      if (!ScoreRanking.qualifies(rank, scoreCount)) {
        return new RestoreResult(false, rank, 0);
      }
      try (PreparedStatement statement = connection.prepareStatement(
          "UPDATE `scores` SET `deletion-time` = NULL, `deleted-by-user-id` = NULL WHERE `id` = ?")) {
        statement.setLong(1, scoreId);
        statement.executeUpdate();
      }
      return new RestoreResult(true, rank, prune(connection, gameId, scoreCount));
    });
  }

  /**
   * Moves a game to the recycle bin. Its scores and tokens stay untouched. Increments the game's revision.
   *
   * @param gameId the game
   * @throws GameNotFoundException when the game does not exist or is already in the recycle bin
   * @throws RepositoryException when the database fails
   */
  public void softDeleteGame(long gameId) {
    inTransaction(connection -> {
      lockGame(connection, gameId);
      try (PreparedStatement statement = connection.prepareStatement(
          "UPDATE `games` SET `deletion-time` = ?, `revision` = `revision` + 1 WHERE `id` = ?")) {
        statement.setTimestamp(1, Timestamp.from(now()), utc());
        statement.setLong(2, gameId);
        statement.executeUpdate();
      }
      return null;
    });
  }

  /**
   * Restores a game from the recycle bin together with its scores. Increments the game's revision.
   *
   * @param gameId the game
   * @throws GameNotFoundException when the game does not exist or is not in the recycle bin
   * @throws RepositoryException when the database fails
   */
  public void restoreGame(long gameId) {
    inTransaction(connection -> {
      if (lockDeletedGame(connection, gameId, null) == null) {
        throw new GameNotFoundException(gameId);
      }
      try (PreparedStatement statement = connection.prepareStatement(
          "UPDATE `games` SET `deletion-time` = NULL, `revision` = `revision` + 1 WHERE `id` = ?")) {
        statement.setLong(1, gameId);
        statement.executeUpdate();
      }
      return null;
    });
  }

  /**
   * Deletes a score in the recycle bin for good.
   *
   * @param scoreId the score
   * @throws ScoreNotFoundException when the score does not exist or is not in the recycle bin
   * @throws RepositoryException when the database fails
   */
  public void purgeScore(long scoreId) {
    inTransaction(connection -> {
      if (!purgeScoreRow(connection, scoreId, null)) {
        throw new ScoreNotFoundException(scoreId);
      }
      return null;
    });
  }

  /**
   * Deletes a game in the recycle bin for good, with its scores and add-score tokens.
   *
   * @param gameId the game
   * @return how many scores were deleted with it
   * @throws GameNotFoundException when the game does not exist or is not in the recycle bin
   * @throws RepositoryException when the database fails
   */
  public int purgeGame(long gameId) {
    return inTransaction(connection -> {
      int scores = purgeGameRow(connection, gameId, null);
      if (scores < 0) {
        throw new GameNotFoundException(gameId);
      }
      return scores;
    });
  }

  /**
   * Empties the recycle bin of a user in one transaction: deletes for good every game of the user whose
   * {@code deletion-time} lies before a time, with its scores and add-score tokens, and every score in the recycle bin
   * of a live game that the user owns or that the user submitted and deleted before that time. A repeat deletes
   * nothing.
   *
   * @param userId the game owner or deleting player
   * @param before the exclusive upper bound of the {@code deletion-time}
   * @return how many games and scores were deleted, counting the scores that left with their game
   * @throws RepositoryException when the database fails
   */
  public PurgeResult emptyRecycleBin(long userId, Instant before) {
    return inTransaction(connection -> {
      int games = 0;
      int scores = 0;
      for (long gameId : binGameIds(connection, userId, before)) {
        int removed = purgeGameRow(connection, gameId, null);
        if (removed >= 0) {
          games++;
          scores += removed;
        }
      }
      for (long scoreId : binScoreIds(connection, userId, before)) {
        if (purgeScoreRow(connection, scoreId, null)) {
          scores++;
        }
      }
      return new PurgeResult(games, scores);
    });
  }

  private static List<Long> binGameIds(Connection connection, long ownerId, Instant before) throws SQLException {
    String sql = "SELECT `id` FROM `games` WHERE `owner-user-id` = ? "
        + "AND `deletion-time` IS NOT NULL AND `deletion-time` < ? ORDER BY `id`";
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, ownerId);
      statement.setTimestamp(2, Timestamp.from(before), utc());
      List<Long> ids = new ArrayList<>();
      try (ResultSet rows = statement.executeQuery()) {
        while (rows.next()) {
          ids.add(rows.getLong(1));
        }
      }
      return ids;
    }
  }

  private static List<Long> binScoreIds(Connection connection, long userId, Instant before) throws SQLException {
    String sql = "SELECT s.`id` FROM `scores` s JOIN `games` g ON g.`id` = s.`game-id` "
        + "WHERE g.`deletion-time` IS NULL AND s.`deletion-time` IS NOT NULL AND s.`deletion-time` < ? "
        + "AND (g.`owner-user-id` = ? OR (s.`player-id` = ? AND s.`deleted-by-user-id` = ?)) ORDER BY s.`id`";
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setTimestamp(1, Timestamp.from(before), utc());
      statement.setLong(2, userId);
      statement.setLong(3, userId);
      statement.setLong(4, userId);
      List<Long> ids = new ArrayList<>();
      try (ResultSet rows = statement.executeQuery()) {
        while (rows.next()) {
          ids.add(rows.getLong(1));
        }
      }
      return ids;
    }
  }

  /**
   * Deletes for good every game and score whose {@code deletion-time} is at least {@link #RETENTION} before
   * {@code now}. Each item is purged in its own transaction, so a restore that wins the race keeps its item.
   *
   * @param now the time to measure the retention against
   * @return how many games and scores were deleted
   * @throws RepositoryException when the database fails
   */
  public PurgeResult purgeExpired(Instant now) {
    Instant cutoff = now.minus(RETENTION).truncatedTo(ChronoUnit.SECONDS);
    int scores = 0;
    for (long scoreId : expiredIds("scores", cutoff)) {
      if (inTransaction(connection -> purgeScoreRow(connection, scoreId, cutoff))) {
        scores++;
      }
    }
    int games = 0;
    for (long gameId : expiredIds("games", cutoff)) {
      int removed = inTransaction(connection -> purgeGameRow(connection, gameId, cutoff));
      if (removed >= 0) {
        games++;
        scores += removed;
      }
    }
    return new PurgeResult(games, scores);
  }

  private List<Long> expiredIds(String table, Instant cutoff) {
    String sql = "SELECT `id` FROM `" + table + "` WHERE `deletion-time` IS NOT NULL AND `deletion-time` <= ?";
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setTimestamp(1, Timestamp.from(cutoff), utc());
      List<Long> ids = new ArrayList<>();
      try (ResultSet rows = statement.executeQuery()) {
        while (rows.next()) {
          ids.add(rows.getLong(1));
        }
      }
      return ids;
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

  private static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.SECONDS);
  }

  /** Returns the game of a score that is, or is not, in the recycle bin; {@code null} when there is no such score. */
  private static Long gameOfScore(Connection connection, long scoreId, boolean deleted) throws SQLException {
    String sql = "SELECT `game-id` FROM `scores` WHERE `id` = ? AND `deletion-time` IS "
        + (deleted ? "NOT NULL" : "NULL");
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, scoreId);
      try (ResultSet rows = statement.executeQuery()) {
        return rows.next() ? rows.getLong(1) : null;
      }
    }
  }

  /**
   * Locks a game row regardless of whether it is in the recycle bin.
   *
   * @throws GameNotFoundException when the game does not exist
   */
  private static void lockAnyGame(Connection connection, long gameId) throws SQLException {
    try (PreparedStatement statement =
        connection.prepareStatement("SELECT `id` FROM `games` WHERE `id` = ? FOR UPDATE")) {
      statement.setLong(1, gameId);
      try (ResultSet rows = statement.executeQuery()) {
        if (!rows.next()) {
          throw new GameNotFoundException(gameId);
        }
      }
    }
  }

  /**
   * Locks a game that is in the recycle bin and, when {@code cutoff} is given, was deleted at or before it.
   *
   * @return the game's {@code score-count}, or {@code null} when no such game exists
   */
  private static Integer lockDeletedGame(Connection connection, long gameId, Instant cutoff) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("SELECT `score-count` FROM `games` WHERE `id` = ? "
        + "AND `deletion-time` IS NOT NULL AND `deletion-time` <= COALESCE(?, `deletion-time`) FOR UPDATE")) {
      statement.setLong(1, gameId);
      if (cutoff == null) {
        statement.setNull(2, Types.TIMESTAMP);
      }
      else {
        statement.setTimestamp(2, Timestamp.from(cutoff), utc());
      }
      try (ResultSet rows = statement.executeQuery()) {
        return rows.next() ? rows.getInt(1) : null;
      }
    }
  }

  /** Deletes a recycled score, limited to those deleted at or before {@code cutoff} when given. */
  private static boolean purgeScoreRow(Connection connection, long scoreId, Instant cutoff) throws SQLException {
    String select = "SELECT `game-id` FROM `scores` WHERE `id` = ? AND `deletion-time` IS NOT NULL";
    Long gameId;
    try (PreparedStatement statement = connection.prepareStatement(select)) {
      statement.setLong(1, scoreId);
      try (ResultSet rows = statement.executeQuery()) {
        gameId = rows.next() ? rows.getLong(1) : null;
      }
    }
    if (gameId == null) {
      return false;
    }
    lockAnyGame(connection, gameId);
    try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `scores` WHERE `id` = ? "
        + "AND `deletion-time` IS NOT NULL AND `deletion-time` <= COALESCE(?, `deletion-time`)")) {
      statement.setLong(1, scoreId);
      if (cutoff == null) {
        statement.setNull(2, Types.TIMESTAMP);
      }
      else {
        statement.setTimestamp(2, Timestamp.from(cutoff), utc());
      }
      return statement.executeUpdate() > 0;
    }
  }

  /**
   * Deletes a recycled game with its scores and add-score tokens, limited to those deleted at or before {@code cutoff}
   * when given.
   *
   * @return the number of scores deleted with it, or -1 when no such game exists
   */
  private static int purgeGameRow(Connection connection, long gameId, Instant cutoff) throws SQLException {
    if (lockDeletedGame(connection, gameId, cutoff) == null) {
      return -1;
    }
    int scores;
    try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM `scores` WHERE `game-id` = ?")) {
      statement.setLong(1, gameId);
      try (ResultSet rows = statement.executeQuery()) {
        rows.next();
        scores = rows.getInt(1);
      }
    }
    try (PreparedStatement statement = connection.prepareStatement(
        "DELETE FROM `tokens` WHERE `type` = 'add-score' AND JSON_VALUE(`data`, '$.\"game-id\"') = ?")) {
      statement.setString(1, Long.toString(gameId));
      statement.executeUpdate();
    }
    try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `games` WHERE `id` = ?")) {
      statement.setLong(1, gameId);
      statement.executeUpdate();
    }
    return scores;
  }

  /** Returns the rank a stored score takes among the scores that rank, ignoring its own deletion state. */
  private static int rankOfStored(Connection connection, long scoreId) throws SQLException {
    String sql = "SELECT COUNT(*) FROM `scores` o JOIN `scores` s ON s.`id` = ? AND o.`game-id` = s.`game-id` "
        + "WHERE o.`deletion-time` IS NULL AND (o.`score` > s.`score` OR (o.`score` = s.`score` AND "
        + "(o.`achievement-time` < s.`achievement-time` OR (o.`achievement-time` = s.`achievement-time` AND "
        + "(o.`creation-time` < s.`creation-time` OR (o.`creation-time` = s.`creation-time` AND o.`id` < s.`id`))))))";
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, scoreId);
      try (ResultSet rows = statement.executeQuery()) {
        rows.next();
        return rows.getInt(1) + 1;
      }
    }
  }

  private static int lockGame(Connection connection, long gameId) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement(
        "SELECT `score-count` FROM `games` WHERE `id` = ? AND `deletion-time` IS NULL FOR UPDATE")) {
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
  static int prune(Connection connection, long gameId, int scoreCount) throws SQLException {
    List<Long> excess = new ArrayList<>();
    String select = "SELECT `id` FROM `scores` WHERE `game-id` = ? AND `deletion-time` IS NULL " + ORDER_BY
        + " LIMIT 9223372036854775807 OFFSET ?";
    try (PreparedStatement statement = connection.prepareStatement(select)) {
      statement.setLong(1, gameId);
      statement.setInt(2, scoreCount);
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
