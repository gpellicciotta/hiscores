package com.pellicciotta.hiscores.server;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stores the notifications that the server creates for users.
 *
 * <p>Every change runs in a transaction that first locks the row of the recipient, so concurrent changes for one
 * user apply one after another. A user keeps at most {@link #MAX_PER_USER} notifications: adding one beyond that
 * deletes the oldest. Unread {@code score-submitted} notifications of one game merge into one that counts the new
 * scores, so a busy game does not flood the owner.</p>
 */
public final class NotificationRepository {
  /** The most notifications a user keeps. */
  public static final int MAX_PER_USER = 100;

  private static final Pattern MERGED = Pattern.compile("^(\\d+) new scores on ");

  /** The severity of a notification. */
  public enum Type {
    /** Informs the recipient. */
    INFO("info"),
    /** Warns the recipient. */
    WARNING("warning");

    private final String wire;

    Type(String wire) {
      this.wire = wire;
    }

    /** Returns the name used in the database and on the wire. */
    public String wire() {
      return wire;
    }

    static Type fromWire(String wire) {
      for (Type type : values()) {
        if (type.wire.equals(wire)) {
          return type;
        }
      }
      throw new IllegalArgumentException("unknown notification type " + wire);
    }
  }

  /** The cause of a notification. */
  public enum Source {
    /** A score placed in a game of the recipient. */
    SCORE_SUBMITTED("score-submitted"),
    /** A score of the recipient moved to the recycle bin. */
    SCORE_REMOVED("score-removed"),
    /** A game of the recipient was deleted by an admin. */
    GAME_REMOVED("game-removed"),
    /** The account of the recipient awaits deletion. */
    ACCOUNT_DELETION_REMINDER("account-deletion-reminder");

    private final String wire;

    Source(String wire) {
      this.wire = wire;
    }

    /** Returns the name used in the database and on the wire. */
    public String wire() {
      return wire;
    }

    static Source fromWire(String wire) {
      for (Source source : values()) {
        if (source.wire.equals(wire)) {
          return source;
        }
      }
      throw new IllegalArgumentException("unknown notification source " + wire);
    }
  }

  /**
   * One notification.
   *
   * @param id the notification identifier
   * @param userId the recipient
   * @param type the severity
   * @param source the cause
   * @param title the short heading
   * @param message the body text
   * @param actionUrl the SPA address the notification opens, or {@code null}
   * @param creationTime when the notification was created or last merged into, in whole seconds
   * @param readTime when the recipient read it, or {@code null} while it is unread
   */
  public record Notification(long id, long userId, Type type, Source source, String title, String message,
      String actionUrl, Instant creationTime, Instant readTime) {
  }

  /** Signals that a notification does not exist or belongs to another user. */
  public static final class NotificationNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param notificationId the missing notification
     */
    public NotificationNotFoundException(long notificationId) {
      super("no notification with id " + notificationId);
    }
  }

  /** Signals that the recipient of a notification does not exist. */
  public static final class UserNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param userId the missing user
     */
    public UserNotFoundException(long userId) {
      super("no user with id " + userId);
    }
  }

  private static final String COLUMNS =
      "`id`, `user-id`, `type`, `source`, `title`, `message`, `action-url`, `creation-time`, `read-time`";

  private final ConnectionSource source;

  /**
   * Creates a repository.
   *
   * @param source opens the connections the repository uses
   */
  public NotificationRepository(ConnectionSource source) {
    this.source = source;
  }

  /**
   * Adds a notification and deletes the user's oldest ones beyond {@link #MAX_PER_USER}.
   *
   * @param userId the recipient
   * @param type the severity
   * @param notificationSource the cause
   * @param title the short heading, at most 250 characters
   * @param message the body text, at most 1000 characters
   * @param actionUrl the SPA address the notification opens, or {@code null}
   * @return the stored notification
   * @throws UserNotFoundException when the recipient does not exist
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Notification add(long userId, Type type, Source notificationSource, String title, String message,
      String actionUrl) {
    return inTransaction(connection -> {
      lockUser(connection, userId);
      return insert(connection, userId, type, notificationSource, title, message, actionUrl);
    });
  }

  /**
   * Notifies a game owner of a score that placed. When the owner has an unread {@code score-submitted}
   * notification of the same game, that notification absorbs the score instead: its text counts the new scores and
   * its creation time moves to now.
   *
   * @param userId the game owner
   * @param gameId the game that got the score
   * @param gameName the name of the game
   * @param playerName the displayed name of the submitter
   * @param score the score value
   * @param rank the 1-based rank the score took
   * @return the new or merged notification
   * @throws UserNotFoundException when the owner does not exist
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Notification addScoreSubmitted(long userId, long gameId, String gameName, String playerName, long score,
      int rank) {
    String actionUrl = "/#/games/" + gameId;
    return inTransaction(connection -> {
      lockUser(connection, userId);
      Notification existing = findUnreadScoreSubmitted(connection, userId, actionUrl);
      if (existing == null) {
        return insert(connection, userId, Type.INFO, Source.SCORE_SUBMITTED, scoreTitle(gameName),
            scoreMessage(playerName, score, rank), actionUrl);
      }
      String sql = "UPDATE `notifications` SET `title` = ?, `message` = ?, `creation-time` = ? WHERE `id` = ?";
      try (PreparedStatement statement = connection.prepareStatement(sql)) {
        statement.setString(1, mergedTitle(gameName));
        statement.setString(2, mergedMessage(scoreCount(existing.message()) + 1, gameName));
        statement.setTimestamp(3, Timestamp.from(now()), utc());
        statement.setLong(4, existing.id());
        statement.executeUpdate();
      }
      return read(connection, existing.id());
    });
  }

  /**
   * Tells whether a user has a notification of a source and title created at or after a time, read or not.
   *
   * @param userId the recipient
   * @param notificationSource the cause
   * @param title the exact heading
   * @param since the earliest creation time that counts
   * @return whether such a notification exists
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public boolean existsSince(long userId, Source notificationSource, String title, Instant since) {
    String sql = "SELECT 1 FROM `notifications` WHERE `user-id` = ? AND `source` = ? AND `title` = ? "
        + "AND `creation-time` >= ? LIMIT 1";
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, userId);
      statement.setString(2, notificationSource.wire());
      statement.setString(3, title);
      statement.setTimestamp(4, Timestamp.from(since), utc());
      try (ResultSet rows = statement.executeQuery()) {
        return rows.next();
      }
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  /**
   * Lists the notifications of a user, newest first.
   *
   * @param userId the recipient
   * @return the notifications, at most {@link #MAX_PER_USER}
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public List<Notification> list(long userId) {
    String sql = "SELECT " + COLUMNS
        + " FROM `notifications` WHERE `user-id` = ? ORDER BY `creation-time` DESC, `id` DESC";
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, userId);
      try (ResultSet rows = statement.executeQuery()) {
        List<Notification> notifications = new ArrayList<>();
        while (rows.next()) {
          notifications.add(map(rows));
        }
        return notifications;
      }
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  /**
   * Marks a notification as read. A notification that is already read keeps its read time.
   *
   * @param userId the recipient
   * @param notificationId the notification
   * @return the updated notification
   * @throws NotificationNotFoundException when the user has no such notification
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Notification markRead(long userId, long notificationId) {
    return inTransaction(connection -> {
      String sql = "UPDATE `notifications` SET `read-time` = ? WHERE `id` = ? AND `user-id` = ? AND `read-time` IS NULL";
      try (PreparedStatement statement = connection.prepareStatement(sql)) {
        statement.setTimestamp(1, Timestamp.from(now()), utc());
        statement.setLong(2, notificationId);
        statement.setLong(3, userId);
        statement.executeUpdate();
      }
      Notification notification = readOrNull(connection, notificationId);
      if (notification == null || notification.userId() != userId) {
        throw new NotificationNotFoundException(notificationId);
      }
      return notification;
    });
  }

  /**
   * Deletes one notification.
   *
   * @param userId the recipient
   * @param notificationId the notification
   * @throws NotificationNotFoundException when the user has no such notification
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public void discard(long userId, long notificationId) {
    inTransaction(connection -> {
      try (PreparedStatement statement =
          connection.prepareStatement("DELETE FROM `notifications` WHERE `id` = ? AND `user-id` = ?")) {
        statement.setLong(1, notificationId);
        statement.setLong(2, userId);
        if (statement.executeUpdate() == 0) {
          throw new NotificationNotFoundException(notificationId);
        }
      }
      return null;
    });
  }

  /**
   * Deletes every notification of a user.
   *
   * @param userId the recipient
   * @return the number of notifications deleted
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public int clearAll(long userId) {
    return inTransaction(connection -> {
      try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `notifications` WHERE `user-id` = ?")) {
        statement.setLong(1, userId);
        return statement.executeUpdate();
      }
    });
  }

  static String scoreTitle(String gameName) {
    return "New score on " + gameName;
  }

  static String scoreMessage(String playerName, long score, int rank) {
    return String.format(Locale.US, "%s scored %,d and took rank %d.", playerName, score, rank);
  }

  static String mergedTitle(String gameName) {
    return "New scores on " + gameName;
  }

  static String mergedMessage(int count, String gameName) {
    return count + " new scores on " + gameName + ".";
  }

  /** Returns how many scores a {@code score-submitted} message stands for. */
  static int scoreCount(String message) {
    Matcher matcher = MERGED.matcher(message);
    return matcher.find() ? Integer.parseInt(matcher.group(1)) : 1;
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
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  private static Calendar utc() {
    return Calendar.getInstance(TimeZone.getTimeZone("UTC"));
  }

  private static Instant now() {
    return Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
  }

  private static void lockUser(Connection connection, long userId) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("SELECT `id` FROM `users` WHERE `id` = ? FOR UPDATE")) {
      statement.setLong(1, userId);
      try (ResultSet rows = statement.executeQuery()) {
        if (!rows.next()) {
          throw new UserNotFoundException(userId);
        }
      }
    }
  }

  private static Notification insert(Connection connection, long userId, Type type, Source notificationSource,
      String title, String message, String actionUrl) throws SQLException {
    String sql = "INSERT INTO `notifications` (`user-id`, `type`, `source`, `title`, `message`, `action-url`, "
        + "`creation-time`) VALUES (?, ?, ?, ?, ?, ?, ?)";
    long id;
    try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
      statement.setLong(1, userId);
      statement.setString(2, type.wire());
      statement.setString(3, notificationSource.wire());
      statement.setString(4, title);
      statement.setString(5, message);
      statement.setString(6, actionUrl);
      statement.setTimestamp(7, Timestamp.from(now()), utc());
      statement.executeUpdate();
      try (ResultSet keys = statement.getGeneratedKeys()) {
        keys.next();
        id = keys.getLong(1);
      }
    }
    prune(connection, userId);
    return read(connection, id);
  }

  /** Deletes the oldest notifications of a user beyond {@link #MAX_PER_USER}. */
  private static void prune(Connection connection, long userId) throws SQLException {
    List<Long> excess = new ArrayList<>();
    String sql = "SELECT `id` FROM `notifications` WHERE `user-id` = ? "
        + "ORDER BY `creation-time` DESC, `id` DESC LIMIT 18446744073709551615 OFFSET " + MAX_PER_USER;
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, userId);
      try (ResultSet rows = statement.executeQuery()) {
        while (rows.next()) {
          excess.add(rows.getLong(1));
        }
      }
    }
    try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `notifications` WHERE `id` = ?")) {
      for (long id : excess) {
        statement.setLong(1, id);
        statement.executeUpdate();
      }
    }
  }

  private static Notification findUnreadScoreSubmitted(Connection connection, long userId, String actionUrl)
      throws SQLException {
    String sql = "SELECT " + COLUMNS + " FROM `notifications` WHERE `user-id` = ? AND `source` = 'score-submitted' "
        + "AND `read-time` IS NULL AND `action-url` = ? ORDER BY `id` DESC LIMIT 1 FOR UPDATE";
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, userId);
      statement.setString(2, actionUrl);
      try (ResultSet rows = statement.executeQuery()) {
        return rows.next() ? map(rows) : null;
      }
    }
  }

  private static Notification read(Connection connection, long id) throws SQLException {
    Notification notification = readOrNull(connection, id);
    if (notification == null) {
      throw new NotificationNotFoundException(id);
    }
    return notification;
  }

  private static Notification readOrNull(Connection connection, long id) throws SQLException {
    try (PreparedStatement statement =
        connection.prepareStatement("SELECT " + COLUMNS + " FROM `notifications` WHERE `id` = ?")) {
      statement.setLong(1, id);
      try (ResultSet rows = statement.executeQuery()) {
        return rows.next() ? map(rows) : null;
      }
    }
  }

  private static Notification map(ResultSet rows) throws SQLException {
    Timestamp read = rows.getTimestamp("read-time", utc());
    return new Notification(rows.getLong("id"), rows.getLong("user-id"), Type.fromWire(rows.getString("type")),
        Source.fromWire(rows.getString("source")), rows.getString("title"), rows.getString("message"),
        rows.getString("action-url"), rows.getTimestamp("creation-time", utc()).toInstant(),
        read == null ? null : read.toInstant());
  }
}
