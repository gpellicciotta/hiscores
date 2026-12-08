package com.pellicciotta.hiscores.server;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TimeZone;

/**
 * Stores the tokens: session tokens, sign-in one-time passcodes, and the {@code add-score} tokens of games.
 *
 * <p>Session and {@code add-score} tokens carry a random secret, the Bearer value, in the unique {@code secret}
 * column; an {@code add-score} secret stays readable, so the owner can copy the sharing link again. A one-time
 * passcode lives in {@code data} and is never a Bearer value. A token whose expiry time has passed counts as
 * missing: lookups skip it, and {@link #purgeExpired()} deletes it.</p>
 */
public final class TokenRepository {
  private static final int SECRET_BYTES = 32;
  private static final int PASSCODE_LENGTH = 8;
  private static final String PASSCODE_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
  private static final SecureRandom RANDOM = new SecureRandom();

  /** The kind of a token. */
  public enum Type {
    /** Proves a signed-in user for 30 days. */
    SESSION("session"),
    /** Exchanges once for a session during sign-in. */
    ONE_TIME_CODE("one-time-code"),
    /** Lets its holder submit scores to one game. */
    ADD_SCORE("add-score");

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
      throw new IllegalArgumentException("unknown token type " + wire);
    }
  }

  /**
   * One token.
   *
   * @param id the token identifier
   * @param type the kind of token
   * @param userId the owning user, or {@code null} for an {@code add-score} token
   * @param secret the Bearer value, or {@code null} for a one-time passcode
   * @param data the payload: the passcode, or {@code {"game-id": 12}} for an {@code add-score} token
   * @param creationTime when the token was created, in whole seconds
   * @param lastActivityTime when the token last changed, in whole seconds
   * @param expiryTime when the token stops working, or {@code null} when it never expires
   */
  public record Token(long id, Type type, Long userId, String secret, String data, Instant creationTime,
      Instant lastActivityTime, Instant expiryTime) {
    /**
     * Tells whether the token has expired. A token expires at its expiry time.
     *
     * @param now the current time
     * @return {@code true} when the token has an expiry time that is not after {@code now}
     */
    public boolean isExpiredAt(Instant now) {
      return expiryTime != null && !expiryTime.isAfter(now);
    }

    /**
     * Returns the game of an {@code add-score} token.
     *
     * @return the game identifier
     * @throws IllegalStateException when the token is of another type or its payload holds no game
     */
    public long gameId() {
      if (type != Type.ADD_SCORE || data == null) {
        throw new IllegalStateException("token " + id + " is not an add-score token");
      }
      try {
        return JsonParser.parseString(data).getAsJsonObject().get("game-id").getAsLong();
      }
      catch (JsonParseException | IllegalStateException | NullPointerException | NumberFormatException e) {
        throw new IllegalStateException("token " + id + " has no game", e);
      }
    }
  }

  /**
   * One row of the administrator's token list: a session or {@code add-score} token without its secret, with the
   * names of the user or the game it belongs to.
   *
   * @param token the token, whose {@code secret} is {@code null}
   * @param userEmail the email address of the owning user, or {@code null} for an {@code add-score} token
   * @param userName the name of the owning user, or {@code null} for an {@code add-score} token
   * @param gameId the game of an {@code add-score} token, or {@code null} for a session
   * @param gameName the name of that game, or {@code null} when it has none
   */
  public record Listing(Token token, String userEmail, String userName, Long gameId, String gameName) {
  }

  private static final String COLUMNS =
      "`id`, `type`, `user-id`, `secret`, `data`, `creation-time`, `last-activity-time`, `expiry-time`";
  static final String GAME_FILTER = "`type` = 'add-score' AND JSON_VALUE(`data`, '$.\"game-id\"') = ?";

  private final ConnectionSource source;
  private final Clock clock;

  /**
   * Creates a repository that reads the current time from the system clock.
   *
   * @param source opens the connections the repository uses
   */
  public TokenRepository(ConnectionSource source) {
    this(source, Clock.systemUTC());
  }

  /**
   * Creates a repository.
   *
   * @param source opens the connections the repository uses
   * @param clock tells the current time, which decides whether a token has expired
   */
  public TokenRepository(ConnectionSource source, Clock clock) {
    this.source = source;
    this.clock = clock;
  }

  /**
   * Creates a session token with a random secret.
   *
   * @param userId the signed-in user
   * @param expiryTime when the session ends, or {@code null} for none
   * @return the stored token
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Token createSession(long userId, Instant expiryTime) {
    return insert(Type.SESSION, userId, newSecret(), null, expiryTime);
  }

  /**
   * Creates a one-time passcode of {@value #PASSCODE_LENGTH} random letters and digits, held in {@code data}.
   *
   * @param userId the user who signs in
   * @param expiryTime when the passcode stops working, or {@code null} for none
   * @return the stored token
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Token createOneTimeCode(long userId, Instant expiryTime) {
    StringBuilder code = new StringBuilder();
    for (int index = 0; index < PASSCODE_LENGTH; index++) {
      code.append(PASSCODE_ALPHABET.charAt(RANDOM.nextInt(PASSCODE_ALPHABET.length())));
    }
    return insert(Type.ONE_TIME_CODE, userId, null, code.toString(), expiryTime);
  }

  /**
   * Creates an {@code add-score} token with a random secret. The game is not checked.
   *
   * @param gameId the game the token submits scores to
   * @param expiryTime when the token stops working, or {@code null} for none
   * @return the stored token
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Token createAddScore(long gameId, Instant expiryTime) {
    JsonObject data = new JsonObject();
    data.addProperty("game-id", gameId);
    return insert(Type.ADD_SCORE, null, newSecret(), data.toString(), expiryTime);
  }

  /**
   * Finds a Bearer token by its secret. One-time passcodes and expired tokens are not found.
   *
   * @param secret the Bearer value
   * @return the session or {@code add-score} token, or empty when none matches
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Optional<Token> findActiveBySecret(String secret) {
    String sql = "SELECT " + COLUMNS + " FROM `tokens` WHERE `secret` = ? AND `type` IN ('session', 'add-score') "
        + "AND (`expiry-time` IS NULL OR `expiry-time` > ?)";
    return queryOne(sql, statement -> {
      statement.setString(1, secret);
      statement.setTimestamp(2, now(), utc());
    });
  }

  /**
   * Finds any token by identifier, expired or not.
   *
   * @param id the token identifier
   * @return the token, or empty when none has this identifier
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Optional<Token> findById(long id) {
    return queryOne("SELECT " + COLUMNS + " FROM `tokens` WHERE `id` = ?", statement -> statement.setLong(1, id));
  }

  /**
   * Lists the unexpired {@code add-score} tokens of a game, oldest first.
   *
   * @param gameId the game
   * @return the tokens
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public List<Token> listAddScore(long gameId) {
    String sql = "SELECT " + COLUMNS + " FROM `tokens` WHERE " + GAME_FILTER
        + " AND (`expiry-time` IS NULL OR `expiry-time` > ?) ORDER BY `id`";
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setString(1, Long.toString(gameId));
      statement.setTimestamp(2, now(), utc());
      try (ResultSet rows = statement.executeQuery()) {
        List<Token> tokens = new ArrayList<>();
        while (rows.next()) {
          tokens.add(map(rows));
        }
        return tokens;
      }
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  /**
   * Reads one page of the unexpired {@code add-score} tokens of a game, with their secrets.
   *
   * @param gameId the game
   * @param fetch the key range, order, and limit of the page
   * @return the tokens in the order of the fetch
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public List<Token> pageAddScore(long gameId, Paging.Fetch fetch) {
    String sql = "SELECT " + COLUMNS + " FROM `tokens`"
        + fetch.where("`id`", GAME_FILTER + " AND (`expiry-time` IS NULL OR `expiry-time` > ?)")
        + fetch.orderAndLimit("`id`");
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setString(1, Long.toString(gameId));
      statement.setTimestamp(2, now(), utc());
      fetch.bind(statement, 3);
      try (ResultSet rows = statement.executeQuery()) {
        List<Token> tokens = new ArrayList<>();
        while (rows.next()) {
          tokens.add(map(rows));
        }
        return tokens;
      }
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  /**
   * Finds one unexpired {@code add-score} token of a game.
   *
   * @param gameId the game
   * @param tokenId the token identifier
   * @return the token, or empty when the game has no such token
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public Optional<Token> findAddScore(long gameId, long tokenId) {
    String sql = "SELECT " + COLUMNS + " FROM `tokens` WHERE `id` = ? AND " + GAME_FILTER
        + " AND (`expiry-time` IS NULL OR `expiry-time` > ?)";
    return queryOne(sql, statement -> {
      statement.setLong(1, tokenId);
      statement.setString(2, Long.toString(gameId));
      statement.setTimestamp(3, now(), utc());
    });
  }

  /**
   * Deletes one token.
   *
   * @param id the token identifier
   * @return whether a token was deleted
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public boolean revoke(long id) {
    return update("DELETE FROM `tokens` WHERE `id` = ?", statement -> statement.setLong(1, id)) > 0;
  }

  /**
   * Deletes one {@code add-score} token of a game.
   *
   * @param gameId the game
   * @param tokenId the token identifier
   * @return whether a token was deleted; {@code false} when the token belongs to another game
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public boolean revokeAddScore(long gameId, long tokenId) {
    return update("DELETE FROM `tokens` WHERE `id` = ? AND " + GAME_FILTER, statement -> {
      statement.setLong(1, tokenId);
      statement.setString(2, Long.toString(gameId));
    }) > 0;
  }

  /**
   * Deletes every {@code add-score} token of a game, expired ones too.
   *
   * @param gameId the game
   * @return the number of tokens deleted
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public int revokeAllAddScore(long gameId) {
    return update("DELETE FROM `tokens` WHERE " + GAME_FILTER, statement -> statement.setString(1, Long.toString(gameId)));
  }

  /**
   * Deletes every session token of a user, as when the user signs out everywhere.
   *
   * @param userId the user
   * @return the number of sessions deleted
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public int revokeSessionsOf(long userId) {
    return update("DELETE FROM `tokens` WHERE `user-id` = ? AND `type` = 'session'",
        statement -> statement.setLong(1, userId));
  }

  /**
   * Reads one page of the session and {@code add-score} tokens of all users and games, expired ones included.
   * One-time passcodes are not listed, and no row carries a secret.
   *
   * @param fetch the key range, order, and limit of the page
   * @return the rows in the order of the fetch
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public List<Listing> page(Paging.Fetch fetch) {
    String sql = "SELECT t.`id`, t.`type`, t.`user-id`, t.`data`, t.`creation-time`, t.`last-activity-time`, "
        + "t.`expiry-time`, u.`email` AS `user-email`, u.`name` AS `user-name` FROM `tokens` t "
        + "LEFT JOIN `users` u ON u.`id` = t.`user-id`"
        + fetch.where("t.`id`", "t.`type` IN ('session', 'add-score')") + fetch.orderAndLimit("t.`id`");
    try (Connection connection = source.open()) {
      List<Listing> rows = new ArrayList<>();
      try (PreparedStatement statement = connection.prepareStatement(sql)) {
        fetch.bind(statement, 1);
        try (ResultSet result = statement.executeQuery()) {
          while (result.next()) {
            Token token = new Token(result.getLong("id"), Type.fromWire(result.getString("type")), userIdOf(result), null,
                result.getString("data"), result.getTimestamp("creation-time", utc()).toInstant(),
                result.getTimestamp("last-activity-time", utc()).toInstant(), expiryOf(result));
            Long gameId = token.type() == Type.ADD_SCORE ? gameIdOf(token) : null;
            rows.add(new Listing(token, result.getString("user-email"), result.getString("user-name"), gameId, null));
          }
        }
      }
      return withGameNames(connection, rows);
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  private static Long gameIdOf(Token token) {
    try {
      return token.gameId();
    }
    catch (IllegalStateException e) {
      return null;
    }
  }

  private static List<Listing> withGameNames(Connection connection, List<Listing> rows) throws SQLException {
    List<Long> gameIds = rows.stream().map(Listing::gameId).filter(Objects::nonNull).distinct().toList();
    if (gameIds.isEmpty()) {
      return rows;
    }
    Map<Long, String> names = new HashMap<>();
    String marks = String.join(", ", Collections.nCopies(gameIds.size(), "?"));
    try (PreparedStatement statement =
        connection.prepareStatement("SELECT `id`, `name` FROM `games` WHERE `id` IN (" + marks + ")")) {
      for (int index = 0; index < gameIds.size(); index++) {
        statement.setLong(index + 1, gameIds.get(index));
      }
      try (ResultSet result = statement.executeQuery()) {
        while (result.next()) {
          names.put(result.getLong("id"), result.getString("name"));
        }
      }
    }
    return rows.stream().map(row -> row.gameId() == null ? row
        : new Listing(row.token(), row.userEmail(), row.userName(), row.gameId(), names.get(row.gameId()))).toList();
  }

  /**
   * Deletes one session or {@code add-score} token, expired or not. A one-time passcode is not touched.
   *
   * @param id the token identifier
   * @return whether a token was deleted
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public boolean revokeListed(long id) {
    return update("DELETE FROM `tokens` WHERE `id` = ? AND `type` IN ('session', 'add-score')",
        statement -> statement.setLong(1, id)) > 0;
  }

  /**
   * Deletes the session tokens of a user except one, as when an account is marked for deletion from a session that
   * stays.
   *
   * @param userId the user
   * @param keepTokenId the token to keep, or {@code 0} for none
   * @return the number of sessions deleted
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public int revokeSessionsExcept(long userId, long keepTokenId) {
    return update("DELETE FROM `tokens` WHERE `user-id` = ? AND `type` = 'session' AND `id` <> ?", statement -> {
      statement.setLong(1, userId);
      statement.setLong(2, keepTokenId);
    });
  }

  /**
   * Uses a one-time passcode: deletes it when it belongs to the user, matches, and has not expired. Of concurrent
   * attempts with one passcode, exactly one succeeds.
   *
   * @param userId the user who signs in
   * @param code the passcode
   * @return whether the passcode was valid
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public boolean consumeOneTimeCode(long userId, String code) {
    String sql = "DELETE FROM `tokens` WHERE `user-id` = ? AND `type` = 'one-time-code' AND `data` = ? "
        + "AND (`expiry-time` IS NULL OR `expiry-time` > ?)";
    return update(sql, statement -> {
      statement.setLong(1, userId);
      statement.setString(2, code);
      statement.setTimestamp(3, now(), utc());
    }) > 0;
  }

  /**
   * Counts the session tokens that have not expired.
   *
   * @return the number of signed-in sessions
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public long countActiveSessions() {
    String sql = "SELECT COUNT(*) FROM `tokens` WHERE `type` = 'session' AND (`expiry-time` IS NULL OR `expiry-time` > ?)";
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setTimestamp(1, now(), utc());
      try (ResultSet rows = statement.executeQuery()) {
        rows.next();
        return rows.getLong(1);
      }
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  /**
   * Deletes every token whose expiry time has passed.
   *
   * @return the number of tokens deleted
   * @throws HiscoreRepository.RepositoryException when the database fails
   */
  public int purgeExpired() {
    return update("DELETE FROM `tokens` WHERE `expiry-time` IS NOT NULL AND `expiry-time` <= ?",
        statement -> statement.setTimestamp(1, now(), utc()));
  }

  @FunctionalInterface
  private interface Binder {
    void bind(PreparedStatement statement) throws SQLException;
  }

  private Token insert(Type type, Long userId, String secret, String data, Instant expiryTime) {
    String sql = "INSERT INTO `tokens` (`type`, `user-id`, `secret`, `data`, `expiry-time`) VALUES (?, ?, ?, ?, ?)";
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
      statement.setString(1, type.wire());
      if (userId == null) {
        statement.setNull(2, Types.BIGINT);
      }
      else {
        statement.setLong(2, userId);
      }
      statement.setString(3, secret);
      statement.setString(4, data);
      if (expiryTime == null) {
        statement.setNull(5, Types.TIMESTAMP);
      }
      else {
        statement.setTimestamp(5, Timestamp.from(expiryTime.truncatedTo(ChronoUnit.SECONDS)), utc());
      }
      statement.executeUpdate();
      long id;
      try (ResultSet keys = statement.getGeneratedKeys()) {
        keys.next();
        id = keys.getLong(1);
      }
      try (PreparedStatement select =
          connection.prepareStatement("SELECT " + COLUMNS + " FROM `tokens` WHERE `id` = ?")) {
        select.setLong(1, id);
        try (ResultSet rows = select.executeQuery()) {
          rows.next();
          return map(rows);
        }
      }
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  private Optional<Token> queryOne(String sql, Binder binder) {
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      binder.bind(statement);
      try (ResultSet rows = statement.executeQuery()) {
        return rows.next() ? Optional.of(map(rows)) : Optional.empty();
      }
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  private int update(String sql, Binder binder) {
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      binder.bind(statement);
      return statement.executeUpdate();
    }
    catch (SQLException e) {
      throw new HiscoreRepository.RepositoryException(e);
    }
  }

  private Timestamp now() {
    return Timestamp.from(clock.instant().truncatedTo(ChronoUnit.SECONDS));
  }

  private static Calendar utc() {
    return Calendar.getInstance(TimeZone.getTimeZone("UTC"));
  }

  private static String newSecret() {
    byte[] bytes = new byte[SECRET_BYTES];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private static Long userIdOf(ResultSet rows) throws SQLException {
    long userId = rows.getLong("user-id");
    return rows.wasNull() ? null : userId;
  }

  private static Instant expiryOf(ResultSet rows) throws SQLException {
    Timestamp expiry = rows.getTimestamp("expiry-time", utc());
    return expiry == null ? null : expiry.toInstant();
  }

  private static Token map(ResultSet rows) throws SQLException {
    return new Token(rows.getLong("id"), Type.fromWire(rows.getString("type")), userIdOf(rows),
        rows.getString("secret"), rows.getString("data"), rows.getTimestamp("creation-time", utc()).toInstant(),
        rows.getTimestamp("last-activity-time", utc()).toInstant(), expiryOf(rows));
  }
}
