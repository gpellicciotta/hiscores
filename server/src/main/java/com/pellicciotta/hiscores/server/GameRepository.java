package com.pellicciotta.hiscores.server;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Optional;
import java.util.TimeZone;

/**
 * Stores the games of the leaderboards in MariaDB.
 *
 * <p>Every write increments the {@code revision} of the game, including a move to the recycle bin and a restore. A
 * write that names the revision it expects changes nothing when the game has moved on. A game name is unique across all
 * games, deleted ones included, and compared exactly. Scores and ranking stay with {@link HiscoreRepository}.</p>
 */
public final class GameRepository {
  /**
   * One game.
   *
   * @param id the game identifier
   * @param ownerId the user who owns the game
   * @param ownerName the display name of the owner
   * @param name the unique name
   * @param description the description, or {@code null}
   * @param scoreCount how many scores the leaderboard keeps
   * @param creationTime when the game was created, in whole seconds
   * @param lastUpdateTime when the game last changed, in whole seconds
   * @param deletionTime when the game moved to the recycle bin, or {@code null}
   * @param revision the number that changes on every write, starting at 1
   */
  public record Game(long id, long ownerId, String ownerName, String name, String description, int scoreCount,
      Instant creationTime, Instant lastUpdateTime, Instant deletionTime, int revision) {
  }

  /**
   * The fields of a game that an update changes.
   *
   * @param name the new name, or {@code null} to keep it
   * @param hasDescription whether {@code description} replaces the stored one, which a {@code null} then clears
   * @param description the new description, or {@code null} to clear it when {@code hasDescription}
   * @param scoreCount the new cutoff, or {@code null} to keep it
   */
  public record Changes(String name, boolean hasDescription, String description, Integer scoreCount) {
  }

  /** Signals that another game already has the name. */
  public static final class DuplicateGameNameException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param cause the database failure
     */
    public DuplicateGameNameException(SQLException cause) {
      super("a game with this name already exists", cause);
    }
  }

  /** Signals that a write expected another revision than the game has. */
  public static final class StaleRevisionException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final transient Game current;

    /**
     * Creates the exception.
     *
     * @param current the game as it is stored
     */
    public StaleRevisionException(Game current) {
      super("game " + current.id() + " is at revision " + current.revision());
      this.current = current;
    }

    /** Returns the game as it is stored. */
    public Game current() {
      return current;
    }
  }

  /** Signals that a game is in the recycle bin already. */
  public static final class AlreadyDeletedException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param gameId the game
     */
    public AlreadyDeletedException(long gameId) {
      super("game " + gameId + " is in the recycle bin already");
    }
  }

  /** Signals that a game is not in the recycle bin. */
  public static final class NotDeletedException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param gameId the game
     */
    public NotDeletedException(long gameId) {
      super("game " + gameId + " is not in the recycle bin");
    }
  }

  private static final String SELECT = "SELECT g.`id`, g.`owner-user-id`, u.`name` AS `owner-name`, g.`name`, "
      + "g.`description`, g.`score-count`, g.`creation-time`, g.`last-update-time`, g.`deletion-time`, g.`revision` "
      + "FROM `games` g JOIN `users` u ON u.`id` = g.`owner-user-id`";
  private static final int DUPLICATE_KEY = 1062;
  private static final char LIKE_ESCAPE = '|';

  private final ConnectionSource source;

  /**
   * Creates a repository.
   *
   * @param source opens the connections the repository uses
   */
  public GameRepository(ConnectionSource source) {
    this.source = source;
  }

  /**
   * Checks whether any game, including a deleted one, reserves the exact name.
   *
   * @param name the name to check
   * @return whether the name is already in use
   */
  public boolean hasName(String name) {
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM `games` WHERE `name` = ? LIMIT 1")) {
      statement.setString(1, name);
      try (ResultSet rows = statement.executeQuery()) {
        return rows.next();
      }
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  /**
   * Creates a game at revision 1.
   *
   * @param ownerId the owner
   * @param name the unique name
   * @param description the description, or {@code null}
   * @param scoreCount the cutoff, from {@value HiscoreRepository#MIN_SCORE_COUNT} to
   *     {@value HiscoreRepository#MAX_SCORE_COUNT}
   * @return the stored game
   * @throws DuplicateGameNameException when a game has the name
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Game create(long ownerId, String name, String description, int scoreCount) {
    String sql = "INSERT INTO `games` (`owner-user-id`, `name`, `description`, `score-count`) VALUES (?, ?, ?, ?)";
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
      statement.setLong(1, ownerId);
      statement.setString(2, name);
      statement.setString(3, description);
      statement.setInt(4, scoreCount);
      statement.executeUpdate();
      long id;
      try (ResultSet keys = statement.getGeneratedKeys()) {
        keys.next();
        id = keys.getLong(1);
      }
      return read(connection, id).orElseThrow();
    }
    catch (SQLException e) {
      throw failure(e);
    }
  }

  /**
   * Finds a game, whether or not it is in the recycle bin.
   *
   * @param id the game identifier
   * @return the game, or empty when none has this identifier
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Optional<Game> findById(long id) {
    try (Connection connection = source.open()) {
      return read(connection, id);
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  /**
   * Reads one page of the games that are not in the recycle bin, ordered by name. The bounds of the fetch are game
   * identifiers that stand for the name of that game.
   *
   * @param fetch the key range, order, and limit of the page
   * @param text keeps the games whose name contains it, ignoring case, or {@code null} for every game
   * @param ownerId keeps the games of this owner, or {@code null} for every owner
   * @return the games in the order of the fetch
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public List<Game> page(Paging.Fetch fetch, String text, Long ownerId) {
    List<String> conditions = new ArrayList<>();
    conditions.add("g.`deletion-time` IS NULL");
    if (text != null && !text.isEmpty()) {
      conditions.add("LOWER(g.`name`) LIKE LOWER(?) ESCAPE '" + LIKE_ESCAPE + "'");
    }
    if (ownerId != null) {
      conditions.add("g.`owner-user-id` = ?");
    }
    if (fetch.after() != null) {
      conditions.add("g.`name` > (SELECT b.`name` FROM `games` b WHERE b.`id` = ?)");
    }
    if (fetch.before() != null) {
      conditions.add("g.`name` < (SELECT b.`name` FROM `games` b WHERE b.`id` = ?)");
    }
    String sql = SELECT + " WHERE " + String.join(" AND ", conditions) + " ORDER BY g.`name` "
        + (fetch.descending() ? "DESC" : "ASC") + " LIMIT " + fetch.limit();
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      int index = 1;
      if (text != null && !text.isEmpty()) {
        statement.setString(index++, "%" + escapeLike(text) + "%");
      }
      if (ownerId != null) {
        statement.setLong(index++, ownerId);
      }
      fetch.bind(statement, index);
      try (ResultSet rows = statement.executeQuery()) {
        List<Game> games = new ArrayList<>();
        while (rows.next()) {
          games.add(map(rows));
        }
        return games;
      }
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  /**
   * Lists the games of an owner that are in the recycle bin.
   *
   * @param ownerId the owner
   * @return the games, newest deletion first
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public List<Game> deletedGames(long ownerId) {
    String sql = SELECT + " WHERE g.`owner-user-id` = ? AND g.`deletion-time` IS NOT NULL "
        + "ORDER BY g.`deletion-time` DESC, g.`id` DESC";
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, ownerId);
      try (ResultSet rows = statement.executeQuery()) {
        List<Game> games = new ArrayList<>();
        while (rows.next()) {
          games.add(map(rows));
        }
        return games;
      }
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  /**
   * Changes the given fields of a game, in the recycle bin or not. A lowered {@code score-count} deletes the lowest
   * ranked scores in the same transaction.
   *
   * @param id the game
   * @param expectedRevision the revision the caller saw, or {@code null} to write whatever the revision is
   * @param changes what to change
   * @return the updated game, at the next revision
   * @throws HiscoreRepository.GameNotFoundException when the game does not exist
   * @throws StaleRevisionException when the game is at another revision than expected
   * @throws DuplicateGameNameException when another game has the new name
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Game update(long id, Long expectedRevision, Changes changes) {
    String sql = "UPDATE `games` SET `name` = COALESCE(?, `name`), "
        + "`description` = CASE WHEN ? THEN ? ELSE `description` END, `score-count` = COALESCE(?, `score-count`), "
        + "`revision` = `revision` + 1 WHERE `id` = ?";
    return inTransaction(id, expectedRevision, (connection, locked) -> {
      try (PreparedStatement statement = connection.prepareStatement(sql)) {
        statement.setString(1, changes.name());
        statement.setBoolean(2, changes.hasDescription());
        statement.setString(3, changes.description());
        if (changes.scoreCount() == null) {
          statement.setNull(4, java.sql.Types.INTEGER);
        }
        else {
          statement.setInt(4, changes.scoreCount());
        }
        statement.setLong(5, id);
        statement.executeUpdate();
      }
      if (changes.scoreCount() != null && changes.scoreCount() < locked.scoreCount()) {
        HiscoreRepository.prune(connection, id, changes.scoreCount());
      }
    });
  }

  /**
   * Moves a game to the recycle bin. Its scores and tokens stay untouched.
   *
   * @param id the game
   * @param expectedRevision the revision the caller saw, or {@code null} to write whatever the revision is
   * @param time when the game is deleted, in whole seconds
   * @return the game, at the next revision
   * @throws HiscoreRepository.GameNotFoundException when the game does not exist
   * @throws StaleRevisionException when the game is at another revision than expected
   * @throws AlreadyDeletedException when the game is in the recycle bin already
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Game softDelete(long id, Long expectedRevision, Instant time) {
    return inTransaction(id, expectedRevision, (connection, locked) -> {
      if (locked.deletionTime() != null) {
        throw new AlreadyDeletedException(id);
      }
      try (PreparedStatement statement = connection.prepareStatement(
          "UPDATE `games` SET `deletion-time` = ?, `revision` = `revision` + 1 WHERE `id` = ?")) {
        statement.setTimestamp(1, Timestamp.from(time.truncatedTo(ChronoUnit.SECONDS)), utc());
        statement.setLong(2, id);
        statement.executeUpdate();
      }
    });
  }

  /**
   * Takes a game out of the recycle bin.
   *
   * @param id the game
   * @param expectedRevision the revision the caller saw, or {@code null} to write whatever the revision is
   * @return the game, at the next revision
   * @throws HiscoreRepository.GameNotFoundException when the game does not exist
   * @throws StaleRevisionException when the game is at another revision than expected
   * @throws NotDeletedException when the game is not in the recycle bin
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Game restore(long id, Long expectedRevision) {
    return inTransaction(id, expectedRevision, (connection, locked) -> {
      if (locked.deletionTime() == null) {
        throw new NotDeletedException(id);
      }
      try (PreparedStatement statement = connection.prepareStatement(
          "UPDATE `games` SET `deletion-time` = NULL, `revision` = `revision` + 1 WHERE `id` = ?")) {
        statement.setLong(1, id);
        statement.executeUpdate();
      }
    });
  }

  /**
   * Deletes a game for good with its scores and add-score tokens, whether or not it is in the recycle bin.
   *
   * @param id the game
   * @return whether a game was deleted
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public boolean deletePermanently(long id) {
    try (Connection connection = source.open()) {
      connection.setAutoCommit(false);
      try {
        if (lock(connection, id) == null) {
          connection.rollback();
          return false;
        }
        try (PreparedStatement statement =
            connection.prepareStatement("DELETE FROM `tokens` WHERE " + TokenRepository.GAME_FILTER)) {
          statement.setString(1, Long.toString(id));
          statement.executeUpdate();
        }
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `games` WHERE `id` = ?")) {
          statement.setLong(1, id);
          statement.executeUpdate();
        }
        connection.commit();
        return true;
      }
      catch (SQLException | RuntimeException e) {
        connection.rollback();
        throw e;
      }
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  @FunctionalInterface
  private interface Write {
    void run(Connection connection, Game locked) throws SQLException;
  }

  /** Locks the game, checks the expected revision, runs the write, and returns the game as it is after it. */
  private Game inTransaction(long id, Long expectedRevision, Write write) {
    try (Connection connection = source.open()) {
      connection.setAutoCommit(false);
      try {
        Game locked = lock(connection, id);
        if (locked == null) {
          throw new HiscoreRepository.GameNotFoundException(id);
        }
        if (expectedRevision != null && expectedRevision != locked.revision()) {
          throw new StaleRevisionException(locked);
        }
        write.run(connection, locked);
        Game updated = read(connection, id).orElseThrow();
        connection.commit();
        return updated;
      }
      catch (SQLException | RuntimeException e) {
        connection.rollback();
        throw e;
      }
    }
    catch (SQLException e) {
      throw failure(e);
    }
  }

  /** Locks the row of a game in any state and returns it, or {@code null} when there is none. */
  private static Game lock(Connection connection, long id) throws SQLException {
    try (PreparedStatement statement =
        connection.prepareStatement("SELECT `id` FROM `games` WHERE `id` = ? FOR UPDATE")) {
      statement.setLong(1, id);
      try (ResultSet rows = statement.executeQuery()) {
        if (!rows.next()) {
          return null;
        }
      }
    }
    return read(connection, id).orElse(null);
  }

  private static Optional<Game> read(Connection connection, long id) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement(SELECT + " WHERE g.`id` = ?")) {
      statement.setLong(1, id);
      try (ResultSet rows = statement.executeQuery()) {
        return rows.next() ? Optional.of(map(rows)) : Optional.empty();
      }
    }
  }

  private static Game map(ResultSet rows) throws SQLException {
    Calendar utc = utc();
    Timestamp deleted = rows.getTimestamp("deletion-time", utc);
    return new Game(rows.getLong("id"), rows.getLong("owner-user-id"), rows.getString("owner-name"),
        rows.getString("name"), rows.getString("description"), rows.getInt("score-count"),
        rows.getTimestamp("creation-time", utc).toInstant(), rows.getTimestamp("last-update-time", utc).toInstant(),
        deleted == null ? null : deleted.toInstant(), rows.getInt("revision"));
  }

  private static String escapeLike(String text) {
    StringBuilder escaped = new StringBuilder();
    for (char character : text.toCharArray()) {
      if (character == LIKE_ESCAPE || character == '%' || character == '_') {
        escaped.append(LIKE_ESCAPE);
      }
      escaped.append(character);
    }
    return escaped.toString();
  }

  private static RuntimeException failure(SQLException e) {
    if (e.getErrorCode() == DUPLICATE_KEY) {
      return new DuplicateGameNameException(e);
    }
    return new HiscoreRepository.RepositoryException(e);
  }

  private static Calendar utc() {
    return Calendar.getInstance(TimeZone.getTimeZone("UTC"));
  }
}
