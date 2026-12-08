package com.pellicciotta.hiscores.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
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
 * Stores the local user accounts, which shadow the accounts of Auth.
 *
 * <p>An account lists its realms: {@code owner} for every account and {@code admin} for administrators. Accounts
 * marked for deletion stay in every result, since they can still sign in to undo the deletion.</p>
 */
public final class UserRepository {
  /** The realm of every account. */
  public static final String REALM_OWNER = "owner";
  /** The realm of an administrator. */
  public static final String REALM_ADMIN = "admin";

  /**
   * One user account.
   *
   * @param id the user identifier
   * @param authUserId the subject identifier in Auth, or {@code null}
   * @param name the display name
   * @param email the primary email address
   * @param realms the realms of the account, such as {@code ["owner", "admin"]}
   * @param timezone the preferred IANA time zone
   * @param creationTime when the account was created, in whole seconds
   * @param lastActivityTime when the account last changed, in whole seconds
   * @param deletionTime when the account was marked for deletion, or {@code null}
   */
  public record User(long id, Long authUserId, String name, String email, List<String> realms, String timezone,
      Instant creationTime, Instant lastActivityTime, Instant deletionTime) {
    /** Returns whether the account holds the {@code admin} realm. */
    public boolean isAdmin() {
      return realms.contains(REALM_ADMIN);
    }
  }

  /** Signals that a user does not exist. */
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

  /** Signals that another user already has the email address or the Auth identity. */
  public static final class DuplicateUserException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param cause the database failure
     */
    public DuplicateUserException(SQLException cause) {
      super("a user with this email or auth identity already exists", cause);
    }
  }

  private static final String COLUMNS = "`id`, `auth-user-id`, `name`, `email`, `realms`, `timezone`, "
      + "`creation-time`, `last-activity-time`, `deletion-time`";
  private static final int DUPLICATE_KEY = 1062;

  private final ConnectionSource source;

  /**
   * Creates a repository.
   *
   * @param source opens the connections the repository uses
   */
  public UserRepository(ConnectionSource source) {
    this.source = source;
  }

  /**
   * Creates a user account.
   *
   * @param authUserId the subject identifier in Auth, or {@code null}
   * @param name the display name, at most 250 characters
   * @param email the email address, at most 250 characters
   * @param realms the realms of the account
   * @param timezone the preferred IANA time zone
   * @return the stored user
   * @throws DuplicateUserException when the email address or the Auth identity is taken
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public User create(Long authUserId, String name, String email, List<String> realms, String timezone) {
    String sql = "INSERT INTO `users` (`auth-user-id`, `name`, `email`, `realms`, `timezone`) VALUES (?, ?, ?, ?, ?)";
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
      if (authUserId == null) {
        statement.setNull(1, java.sql.Types.BIGINT);
      }
      else {
        statement.setLong(1, authUserId);
      }
      statement.setString(2, name);
      statement.setString(3, email);
      statement.setString(4, realmsJson(realms));
      statement.setString(5, timezone);
      statement.executeUpdate();
      long id;
      try (ResultSet keys = statement.getGeneratedKeys()) {
        keys.next();
        id = keys.getLong(1);
      }
      return find(connection, "`id` = ?", id).orElseThrow();
    }
    catch (SQLException e) {
      throw failure(e);
    }
  }

  /**
   * Finds a user by identifier.
   *
   * @param id the user identifier
   * @return the user, or empty when none has this identifier
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Optional<User> findById(long id) {
    return findOne("`id` = ?", id);
  }

  /**
   * Finds a user by email address.
   *
   * @param email the email address
   * @return the user, or empty when none has this address
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Optional<User> findByEmail(String email) {
    return findOne("`email` = ?", email);
  }

  /**
   * Finds a user by the subject identifier in Auth.
   *
   * @param authUserId the Auth identifier
   * @return the user, or empty when none has this identity
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Optional<User> findByAuthUserId(long authUserId) {
    return findOne("`auth-user-id` = ?", authUserId);
  }

  /**
   * Lists every user, including those marked for deletion.
   *
   * @return the users ordered by identifier
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public List<User> list() {
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement("SELECT " + COLUMNS + " FROM `users` ORDER BY `id`");
        ResultSet rows = statement.executeQuery()) {
      List<User> users = new ArrayList<>();
      while (rows.next()) {
        users.add(map(rows));
      }
      return users;
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  /**
   * Reads one page of users, ordered by identifier, including those marked for deletion.
   *
   * @param fetch the key range, order, and limit of the page
   * @return the users in the order of the fetch
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public List<User> page(Paging.Fetch fetch) {
    String sql = "SELECT " + COLUMNS + " FROM `users`" + fetch.where("`id`", null) + fetch.orderAndLimit("`id`");
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      fetch.bind(statement, 1);
      try (ResultSet rows = statement.executeQuery()) {
        List<User> users = new ArrayList<>();
        while (rows.next()) {
          users.add(map(rows));
        }
        return users;
      }
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  /**
   * Changes the given fields of a user.
   *
   * @param id the user identifier
   * @param name the new display name, or {@code null} to keep it
   * @param email the new email address, or {@code null} to keep it
   * @param timezone the new IANA time zone, or {@code null} to keep it
   * @return the updated user
   * @throws UserNotFoundException when the user does not exist
   * @throws DuplicateUserException when another user has the email address
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public User updateAccount(long id, String name, String email, String timezone) {
    return update(id, "UPDATE `users` SET `name` = COALESCE(?, `name`), `email` = COALESCE(?, `email`), "
        + "`timezone` = COALESCE(?, `timezone`) WHERE `id` = ?", statement -> {
          statement.setString(1, name);
          statement.setString(2, email);
          statement.setString(3, timezone);
          statement.setLong(4, id);
        });
  }

  /**
   * Marks an account for deletion, which starts the recovery period.
   *
   * @param id the user identifier
   * @param time when the account is marked, in whole seconds
   * @return {@code true} when the account was marked; {@code false} when it was marked before or does not exist
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public boolean markForDeletion(long id, Instant time) {
    return changed("UPDATE `users` SET `deletion-time` = ? WHERE `id` = ? AND `deletion-time` IS NULL", statement -> {
      statement.setTimestamp(1, Timestamp.from(time.truncatedTo(ChronoUnit.SECONDS)),
          Calendar.getInstance(TimeZone.getTimeZone("UTC")));
      statement.setLong(2, id);
    });
  }

  /**
   * Clears the deletion mark of an account.
   *
   * @param id the user identifier
   * @return {@code true} when the mark was cleared; {@code false} when the account is not marked or does not exist
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public boolean undoDeletion(long id) {
    return changed("UPDATE `users` SET `deletion-time` = NULL WHERE `id` = ? AND `deletion-time` IS NOT NULL",
        statement -> statement.setLong(1, id));
  }

  /**
   * Deletes an account for good, with its games, their scores and tokens, its notifications, and its tokens. The
   * scores the user submitted to other games stay with their {@code player-name} and lose their {@code player-id}.
   *
   * @param id the user identifier
   * @return whether an account was deleted
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public boolean deletePermanently(long id) {
    return delete(id, null);
  }

  /**
   * Lists the accounts marked for deletion.
   *
   * @return the users whose {@code deletion-time} is set, ordered by identifier
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public List<User> listMarkedForDeletion() {
    String sql = "SELECT " + COLUMNS + " FROM `users` WHERE `deletion-time` IS NOT NULL ORDER BY `id`";
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(sql);
        ResultSet rows = statement.executeQuery()) {
      List<User> users = new ArrayList<>();
      while (rows.next()) {
        users.add(map(rows));
      }
      return users;
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  /**
   * Deletes an account for good as {@link #deletePermanently} does, but only while its {@code deletion-time} is set
   * and not after a time, so an account restored meanwhile stays.
   *
   * @param id the user identifier
   * @param cutoff the latest {@code deletion-time} that qualifies
   * @return whether an account was deleted
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public boolean deleteExpired(long id, Instant cutoff) {
    return delete(id, cutoff);
  }

  private boolean delete(long id, Instant cutoff) {
    try (Connection connection = source.open()) {
      connection.setAutoCommit(false);
      try {
        if (cutoff != null && !lockExpired(connection, id, cutoff)) {
          connection.rollback();
          return false;
        }
        List<Long> gameIds = new ArrayList<>();
        try (PreparedStatement statement =
            connection.prepareStatement("SELECT `id` FROM `games` WHERE `owner-user-id` = ?")) {
          statement.setLong(1, id);
          try (ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
              gameIds.add(rows.getLong(1));
            }
          }
        }
        for (long gameId : gameIds) {
          try (PreparedStatement statement =
              connection.prepareStatement("DELETE FROM `tokens` WHERE " + TokenRepository.GAME_FILTER)) {
            statement.setString(1, Long.toString(gameId));
            statement.executeUpdate();
          }
        }
        boolean deleted;
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `users` WHERE `id` = ?")) {
          statement.setLong(1, id);
          deleted = statement.executeUpdate() > 0;
        }
        connection.commit();
        return deleted;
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

  private static boolean lockExpired(Connection connection, long id, Instant cutoff) throws SQLException {
    String sql = "SELECT `id` FROM `users` WHERE `id` = ? AND `deletion-time` IS NOT NULL AND `deletion-time` <= ? "
        + "FOR UPDATE";
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, id);
      statement.setTimestamp(2, Timestamp.from(cutoff.truncatedTo(ChronoUnit.SECONDS)),
          Calendar.getInstance(TimeZone.getTimeZone("UTC")));
      try (ResultSet rows = statement.executeQuery()) {
        return rows.next();
      }
    }
  }

  /**
   * Changes the display name and the email address of a user, as each sign-in does.
   *
   * @param id the user identifier
   * @param name the new display name
   * @param email the new email address
   * @return the updated user
   * @throws UserNotFoundException when the user does not exist
   * @throws DuplicateUserException when another user has the email address
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public User updateProfile(long id, String name, String email) {
    return update(id, "UPDATE `users` SET `name` = ?, `email` = ? WHERE `id` = ?", statement -> {
      statement.setString(1, name);
      statement.setString(2, email);
      statement.setLong(3, id);
    });
  }

  /**
   * Adds a realm to a user; a realm the user already holds is kept once and the others are kept.
   *
   * @param id the user identifier
   * @param realm the realm to add
   * @return the updated user
   * @throws UserNotFoundException when the user does not exist
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public User addRealm(long id, String realm) {
    try (Connection connection = source.open()) {
      connection.setAutoCommit(false);
      try {
        User current = find(connection, "`id` = ? FOR UPDATE", id).orElseThrow(() -> new UserNotFoundException(id));
        if (!current.realms().contains(realm)) {
          List<String> realms = new ArrayList<>(current.realms());
          realms.add(realm);
          try (PreparedStatement statement =
              connection.prepareStatement("UPDATE `users` SET `realms` = ? WHERE `id` = ?")) {
            statement.setString(1, realmsJson(realms));
            statement.setLong(2, id);
            statement.executeUpdate();
          }
        }
        User updated = find(connection, "`id` = ?", id).orElseThrow();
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

  @FunctionalInterface
  private interface Binder {
    void bind(PreparedStatement statement) throws SQLException;
  }

  private User update(long id, String sql, Binder binder) {
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      binder.bind(statement);
      if (statement.executeUpdate() == 0 && find(connection, "`id` = ?", id).isEmpty()) {
        throw new UserNotFoundException(id);
      }
      return find(connection, "`id` = ?", id).orElseThrow(() -> new UserNotFoundException(id));
    }
    catch (SQLException e) {
      throw failure(e);
    }
  }

  private boolean changed(String sql, Binder binder) {
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      binder.bind(statement);
      return statement.executeUpdate() > 0;
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  private Optional<User> findOne(String condition, Object value) {
    try (Connection connection = source.open()) {
      return find(connection, condition, value);
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  private static Optional<User> find(Connection connection, String condition, Object value) throws SQLException {
    try (PreparedStatement statement =
        connection.prepareStatement("SELECT " + COLUMNS + " FROM `users` WHERE " + condition)) {
      statement.setObject(1, value);
      try (ResultSet rows = statement.executeQuery()) {
        return rows.next() ? Optional.of(map(rows)) : Optional.empty();
      }
    }
  }

  private static RuntimeException failure(SQLException e) {
    if (e.getErrorCode() == DUPLICATE_KEY) {
      return new DuplicateUserException(e);
    }
    return new HiscoreRepository.RepositoryException(e);
  }

  private static String realmsJson(List<String> realms) {
    JsonArray array = new JsonArray();
    realms.forEach(array::add);
    return array.toString();
  }

  private static List<String> parseRealms(String json) {
    if (json == null || json.isBlank()) {
      return List.of();
    }
    try {
      JsonElement element = JsonParser.parseString(json);
      List<String> realms = new ArrayList<>();
      if (element.isJsonArray()) {
        element.getAsJsonArray().forEach(realm -> realms.add(realm.getAsString()));
      }
      return List.copyOf(realms);
    }
    catch (JsonParseException | IllegalStateException | UnsupportedOperationException e) {
      return List.of();
    }
  }

  private static User map(ResultSet rows) throws SQLException {
    long authUserId = rows.getLong("auth-user-id");
    Long auth = rows.wasNull() ? null : authUserId;
    Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
    Timestamp deleted = rows.getTimestamp("deletion-time", utc);
    return new User(rows.getLong("id"), auth, rows.getString("name"), rows.getString("email"),
        parseRealms(rows.getString("realms")), rows.getString("timezone"),
        rows.getTimestamp("creation-time", utc).toInstant(), rows.getTimestamp("last-activity-time", utc).toInstant(),
        deleted == null ? null : deleted.toInstant());
  }
}
