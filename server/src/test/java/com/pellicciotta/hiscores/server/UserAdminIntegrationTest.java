package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.pellicciotta.hiscores.server.TokenRepository.Listing;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.UserRepository.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs against a MariaDB selected with HISCORES_TEST_DB_JDBC_URL; skipped when it is not set.
 * The test only adds rows with unique names and identifiers it created itself, so it is safe on a shared database.
 */
@Tag("slow")
class UserAdminIntegrationTest {
  private ConnectionSource source;
  private UserRepository users;
  private TokenRepository tokens;
  private HiscoreRepository hiscores;

  @BeforeEach
  void setUp() throws SQLException {
    String url = System.getenv("HISCORES_TEST_DB_JDBC_URL");
    assumeTrue(url != null && !url.isBlank(), "HISCORES_TEST_DB_JDBC_URL is not set");
    source = ConnectionSource.jdbc(url, System.getenv().getOrDefault("HISCORES_TEST_DB_USER", "hiscores"),
        System.getenv("HISCORES_TEST_DB_PASSWORD"));
    try (Connection connection = source.open()) {
      new SchemaManager(connection).setup();
    }
    users = new UserRepository(source);
    tokens = new TokenRepository(source);
    hiscores = new HiscoreRepository(source);
  }

  private User newUser() {
    String unique = UUID.randomUUID().toString();
    return users.create(null, "Name " + unique, unique + "@example.com", List.of("owner"), "UTC");
  }

  private long newGame(User owner) throws SQLException {
    return insert("INSERT INTO `games` (`owner-user-id`, `name`, `score-count`) VALUES (?, ?, ?)", owner.id(),
        "game-" + UUID.randomUUID(), 25);
  }

  private long insert(String sql, Object... parameters) throws SQLException {
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
      for (int index = 0; index < parameters.length; index++) {
        statement.setObject(index + 1, parameters[index]);
      }
      statement.executeUpdate();
      try (ResultSet keys = statement.getGeneratedKeys()) {
        keys.next();
        return keys.getLong(1);
      }
    }
  }

  private long count(String sql, Object... parameters) throws SQLException {
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      for (int index = 0; index < parameters.length; index++) {
        statement.setObject(index + 1, parameters[index]);
      }
      try (ResultSet rows = statement.executeQuery()) {
        rows.next();
        return rows.getLong(1);
      }
    }
  }

  @Test
  void permanentDeleteKeepsScoresOfOtherGamesWithoutPlayerIdAndRemovesTheRest() throws SQLException {
    User leaver = newUser();
    User other = newUser();
    long ownGame = newGame(leaver);
    long otherGame = newGame(other);
    Instant achieved = Instant.parse("2026-12-01T10:00:00Z");
    hiscores.addScore(ownGame, other.id(), "Visitor", 500, achieved);
    long keptScore = hiscores.addScore(otherGame, leaver.id(), "Leaver", 900, achieved).scoreId();
    Token session = tokens.createSession(leaver.id(), Instant.now().plus(Duration.ofDays(30)));
    Token shared = tokens.createAddScore(ownGame, null);
    Token otherShared = tokens.createAddScore(otherGame, null);
    insert("INSERT INTO `notifications` (`user-id`, `type`, `source`, `title`, `message`) VALUES (?, 'info', "
        + "'score-submitted', 'title', 'message')", leaver.id());

    assertTrue(users.deletePermanently(leaver.id()));

    assertTrue(users.findById(leaver.id()).isEmpty());
    assertEquals(0, count("SELECT COUNT(*) FROM `games` WHERE `id` = ?", ownGame));
    assertEquals(0, count("SELECT COUNT(*) FROM `scores` WHERE `game-id` = ?", ownGame));
    assertEquals(0, count("SELECT COUNT(*) FROM `notifications` WHERE `user-id` = ?", leaver.id()));
    assertTrue(tokens.findById(session.id()).isEmpty());
    assertTrue(tokens.findById(shared.id()).isEmpty());
    assertTrue(tokens.findById(otherShared.id()).isPresent());
    try (Connection connection = source.open();
        PreparedStatement statement =
            connection.prepareStatement("SELECT `player-id`, `player-name` FROM `scores` WHERE `id` = ?")) {
      statement.setLong(1, keptScore);
      try (ResultSet rows = statement.executeQuery()) {
        assertTrue(rows.next(), "the score of another game stays");
        rows.getLong("player-id");
        assertTrue(rows.wasNull(), "the score loses its player-id");
        assertEquals("Leaver", rows.getString("player-name"));
      }
    }
  }

  @Test
  void deleteExpiredRemovesOnlyAnAccountMarkedAtOrBeforeTheCutoffAndLeavesScoresOfOtherGamesWithoutPlayerId()
      throws SQLException {
    User leaver = newUser();
    User other = newUser();
    long ownGame = newGame(leaver);
    long otherGame = newGame(other);
    Instant achieved = Instant.parse("2026-12-01T10:00:00Z");
    long keptScore = hiscores.addScore(otherGame, leaver.id(), "Leaver", 900, achieved).scoreId();
    Instant marked = Instant.parse("2026-11-01T08:00:00Z");
    Instant cutoff = Instant.parse("2026-11-01T08:00:00Z");
    assertFalse(users.deleteExpired(leaver.id(), cutoff), "an account that is not marked stays");
    users.markForDeletion(leaver.id(), marked.plusSeconds(1));
    assertFalse(users.deleteExpired(leaver.id(), cutoff), "an account marked after the cutoff stays");
    assertTrue(users.findById(leaver.id()).isPresent());
    users.undoDeletion(leaver.id());
    users.markForDeletion(leaver.id(), marked);

    assertTrue(users.deleteExpired(leaver.id(), cutoff));

    assertTrue(users.findById(leaver.id()).isEmpty());
    assertEquals(0, count("SELECT COUNT(*) FROM `games` WHERE `id` = ?", ownGame));
    assertEquals(1, count("SELECT COUNT(*) FROM `scores` WHERE `id` = ? AND `player-id` IS NULL "
        + "AND `player-name` = 'Leaver'", keptScore));
    assertTrue(users.findById(other.id()).isPresent());
  }

  @Test
  void theJobDeletesExpiredAccountsAndSendsEachReminderOnce() throws SQLException {
    NotificationRepository notifications = new NotificationRepository(source);
    User leaver = newUser();
    User half = newUser();
    User restored = newUser();
    Instant now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
    users.markForDeletion(leaver.id(), now.minus(Duration.ofDays(31)));
    users.markForDeletion(half.id(), now.minus(Duration.ofDays(16)));
    RecycleBinPurger purger = RecycleBinPurger.forRepositories(hiscores, users, notifications);

    RecycleBinPurger.AccountResult first = purger.runAccounts();
    RecycleBinPurger.AccountResult second = purger.runAccounts();
    users.markForDeletion(restored.id(), now.minus(Duration.ofDays(1)));

    assertTrue(first.deleted() >= 1 && first.reminders() >= 1);
    assertEquals(0, second.reminders());
    assertTrue(users.findById(leaver.id()).isEmpty());
    assertEquals(1, count("SELECT COUNT(*) FROM `notifications` WHERE `user-id` = ? "
        + "AND `source` = 'account-deletion-reminder' AND `title` = 'Account deletion in 15 days'", half.id()));
    assertTrue(notifications.existsSince(half.id(), NotificationRepository.Source.ACCOUNT_DELETION_REMINDER,
        RecycleBinPurger.Reminder.HALF_WAY.title(), now.minus(Duration.ofDays(16))));
    assertFalse(notifications.existsSince(restored.id(), NotificationRepository.Source.ACCOUNT_DELETION_REMINDER,
        RecycleBinPurger.Reminder.HALF_WAY.title(), now.minus(Duration.ofDays(16))));
    assertTrue(users.listMarkedForDeletion().stream().anyMatch(user -> user.id() == half.id()));
    assertTrue(users.listMarkedForDeletion().stream().noneMatch(user -> user.id() == leaver.id()));
  }

  @Test
  void permanentDeleteOfAnUnknownUserChangesNothing() {
    assertFalse(users.deletePermanently(Long.MAX_VALUE));
  }

  @Test
  void markAndUndoDeletionToggleTheDeletionTimeOnce() {
    User user = newUser();
    Instant time = Instant.parse("2026-12-02T11:30:45Z");

    assertTrue(users.markForDeletion(user.id(), time));
    assertFalse(users.markForDeletion(user.id(), time));
    assertEquals(time, users.findById(user.id()).orElseThrow().deletionTime());

    assertTrue(users.undoDeletion(user.id()));
    assertFalse(users.undoDeletion(user.id()));
    assertNull(users.findById(user.id()).orElseThrow().deletionTime());
  }

  @Test
  void updateAccountChangesOnlyTheGivenFields() {
    User user = newUser();

    User updated = users.updateAccount(user.id(), null, null, "Europe/Brussels");

    assertEquals(user.name(), updated.name());
    assertEquals(user.email(), updated.email());
    assertEquals("Europe/Brussels", updated.timezone());
  }

  @Test
  void usersPageWalksByIdentifierInBothDirections() {
    User first = newUser();
    User second = newUser();
    User third = newUser();

    List<User> ascending = users.page(new Paging.Fetch(first.id() - 1, null, false, 3));
    List<User> descending = users.page(new Paging.Fetch(null, third.id() + 1, true, 3));

    assertEquals(List.of(first.id(), second.id(), third.id()), ascending.stream().map(User::id).toList());
    assertEquals(List.of(third.id(), second.id(), first.id()), descending.stream().map(User::id).toList());
    assertEquals(List.of(second.id()), users.page(new Paging.Fetch(first.id(), third.id(), false, 5)).stream()
        .map(User::id).toList());
  }

  @Test
  void tokenListingNamesUsersAndGamesAndHidesSecretsAndPasscodes() throws SQLException {
    User user = newUser();
    long game = newGame(user);
    Token session = tokens.createSession(user.id(), Instant.now().plus(Duration.ofDays(30)));
    Token passcode = tokens.createOneTimeCode(user.id(), Instant.now().plus(Duration.ofMinutes(5)));
    Token shared = tokens.createAddScore(game, null);

    List<Listing> rows = tokens.page(new Paging.Fetch(session.id() - 1, null, false, 10)).stream()
        .filter(row -> row.token().id() >= session.id() && row.token().id() <= shared.id()).toList();

    assertEquals(List.of(session.id(), shared.id()), rows.stream().map(row -> row.token().id()).toList());
    Listing sessionRow = rows.get(0);
    assertEquals(user.email(), sessionRow.userEmail());
    assertEquals(user.name(), sessionRow.userName());
    assertNull(sessionRow.gameId());
    assertNull(sessionRow.token().secret());
    Listing sharedRow = rows.get(1);
    assertEquals(game, sharedRow.gameId());
    assertNotNull(sharedRow.gameName());
    assertNull(sharedRow.userEmail());
    assertNull(sharedRow.token().secret());
    assertTrue(rows.stream().noneMatch(row -> row.token().id() == passcode.id()));
  }

  @Test
  void revokeListedLeavesPasscodesAndRemovesExpiredTokens() {
    User user = newUser();
    Token expired = tokens.createSession(user.id(), Instant.now().minus(Duration.ofDays(1)));
    Token passcode = tokens.createOneTimeCode(user.id(), Instant.now().plus(Duration.ofMinutes(5)));

    assertTrue(tokens.revokeListed(expired.id()));
    assertFalse(tokens.revokeListed(passcode.id()));
    assertTrue(tokens.findById(passcode.id()).isPresent());
  }

  @Test
  void revokeSessionsExceptKeepsOneSession() {
    User user = newUser();
    Instant expiry = Instant.now().plus(Duration.ofDays(30));
    Token keep = tokens.createSession(user.id(), expiry);
    Token drop = tokens.createSession(user.id(), expiry);

    assertEquals(1, tokens.revokeSessionsExcept(user.id(), keep.id()));

    assertTrue(tokens.findById(keep.id()).isPresent());
    assertTrue(tokens.findById(drop.id()).isEmpty());
  }
}
