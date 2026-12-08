package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.TokenRepository.Type;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs against a MariaDB selected with HISCORES_TEST_DB_JDBC_URL; skipped when it is not set.
 * The test only adds users and tokens of its own, so it is safe on a shared development database.
 */
@Tag("slow")
class TokenRepositoryIntegrationTest {
  private ConnectionSource source;
  private TokenRepository repository;
  private long userId;
  private long gameId;

  @BeforeEach
  void setUp() throws SQLException {
    String url = System.getenv("HISCORES_TEST_DB_JDBC_URL");
    assumeTrue(url != null && !url.isBlank(), "HISCORES_TEST_DB_JDBC_URL is not set");
    source = ConnectionSource.jdbc(url, System.getenv().getOrDefault("HISCORES_TEST_DB_USER", "hiscores"),
        System.getenv("HISCORES_TEST_DB_PASSWORD"));
    try (Connection connection = source.open()) {
      new SchemaManager(connection).setup();
    }
    repository = new TokenRepository(source);
    userId = insertUser();
    // A game identifier no other test uses, so the add-score tokens of this test stand alone.
    gameId = 9_000_000_000L + Math.abs(UUID.randomUUID().getMostSignificantBits() % 1_000_000_000L);
  }

  private long insertUser() throws SQLException {
    String unique = UUID.randomUUID().toString();
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO `users` (`name`, `email`) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
      statement.setString(1, "user-" + unique);
      statement.setString(2, unique + "@example.com");
      statement.executeUpdate();
      try (ResultSet keys = statement.getGeneratedKeys()) {
        keys.next();
        return keys.getLong(1);
      }
    }
  }

  private static Instant inOneHour() {
    return Instant.now().plus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
  }

  private static Instant anHourAgo() {
    return Instant.now().minus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
  }

  @Test
  void createSessionStoresAUniqueSecretForTheUser() {
    Instant expiry = inOneHour();

    Token first = repository.createSession(userId, expiry);
    Token second = repository.createSession(userId, expiry);

    assertEquals(Type.SESSION, first.type());
    assertEquals(userId, first.userId());
    assertEquals(expiry, first.expiryTime());
    assertNotNull(first.secret());
    assertTrue(first.secret().length() >= 32);
    assertNotEquals(first.secret(), second.secret());
    assertNotNull(first.creationTime());
    assertNotNull(first.lastActivityTime());
  }

  @Test
  void findActiveBySecretReturnsTheSessionAndAddScoreTokens() {
    Token session = repository.createSession(userId, inOneHour());
    Token addScore = repository.createAddScore(gameId, null);

    assertEquals(session, repository.findActiveBySecret(session.secret()).orElseThrow());
    assertEquals(addScore, repository.findActiveBySecret(addScore.secret()).orElseThrow());
    assertTrue(repository.findActiveBySecret("unknown-" + UUID.randomUUID()).isEmpty());
  }

  @Test
  void anExpiredTokenIsTreatedAsMissing() {
    Token session = repository.createSession(userId, anHourAgo());
    Token addScore = repository.createAddScore(gameId, anHourAgo());

    assertTrue(repository.findActiveBySecret(session.secret()).isEmpty());
    assertTrue(repository.findActiveBySecret(addScore.secret()).isEmpty());
    assertTrue(repository.listAddScore(gameId).isEmpty());
    assertTrue(repository.findAddScore(gameId, addScore.id()).isEmpty());
  }

  @Test
  void countActiveSessionsCountsOnlySessionsThatHaveNotExpired() {
    // Other tests of this class leave sessions behind, so assert the increase and not an absolute count.
    long before = repository.countActiveSessions();
    repository.createSession(userId, inOneHour());
    repository.createSession(userId, null);
    repository.createSession(userId, anHourAgo());
    repository.createAddScore(gameId, inOneHour());
    repository.createOneTimeCode(userId, inOneHour());

    assertEquals(before + 2, repository.countActiveSessions());
  }

  @Test
  void aTokenWithoutExpiryNeverExpires() {
    Token addScore = repository.createAddScore(gameId, null);

    assertNull(addScore.expiryTime());
    assertTrue(repository.findActiveBySecret(addScore.secret()).isPresent());
  }

  @Test
  void createAddScoreBindsTheTokenToTheGameWithoutAUser() {
    Token token = repository.createAddScore(gameId, inOneHour());

    assertEquals(Type.ADD_SCORE, token.type());
    assertNull(token.userId());
    assertEquals(gameId, token.gameId());
  }

  @Test
  void listAddScoreReturnsTheTokensOfOneGameOldestFirst() {
    Token first = repository.createAddScore(gameId, null);
    Token second = repository.createAddScore(gameId, inOneHour());
    repository.createAddScore(gameId + 1, null);

    assertEquals(List.of(first, second), repository.listAddScore(gameId));
  }

  @Test
  void pageAddScoreReadsOneGameInPagesWithoutExpiredTokens() {
    Token first = repository.createAddScore(gameId, null);
    repository.createAddScore(gameId, anHourAgo());
    Token second = repository.createAddScore(gameId, inOneHour());
    Token third = repository.createAddScore(gameId, null);
    repository.createAddScore(gameId + 1, null);

    assertEquals(List.of(first, second, third),
        repository.pageAddScore(gameId, new Paging.Fetch(null, null, false, 10)));
    assertEquals(List.of(first, second), repository.pageAddScore(gameId, new Paging.Fetch(null, null, false, 2)));
    assertEquals(List.of(third), repository.pageAddScore(gameId, new Paging.Fetch(second.id(), null, false, 10)));
    assertEquals(List.of(second, first),
        repository.pageAddScore(gameId, new Paging.Fetch(null, third.id(), true, 10)));
  }

  @Test
  void findAddScoreChecksTheGameOfTheToken() {
    Token token = repository.createAddScore(gameId, null);

    assertEquals(token, repository.findAddScore(gameId, token.id()).orElseThrow());
    assertTrue(repository.findAddScore(gameId + 1, token.id()).isEmpty());
    assertTrue(repository.findAddScore(gameId, Long.MAX_VALUE).isEmpty());
  }

  @Test
  void revokeDeletesOneToken() {
    Token token = repository.createSession(userId, inOneHour());

    assertTrue(repository.revoke(token.id()));
    assertFalse(repository.revoke(token.id()));
    assertTrue(repository.findActiveBySecret(token.secret()).isEmpty());
  }

  @Test
  void revokeAddScoreDeletesOnlyATokenOfThatGame() {
    Token token = repository.createAddScore(gameId, null);

    assertFalse(repository.revokeAddScore(gameId + 1, token.id()));
    assertTrue(repository.revokeAddScore(gameId, token.id()));
    assertFalse(repository.revokeAddScore(gameId, token.id()));
  }

  @Test
  void revokeAllAddScoreDeletesEveryTokenOfTheGameAndNoOtherToken() {
    repository.createAddScore(gameId, null);
    repository.createAddScore(gameId, inOneHour());
    Token other = repository.createAddScore(gameId + 1, null);
    Token session = repository.createSession(userId, inOneHour());

    assertEquals(2, repository.revokeAllAddScore(gameId));
    assertEquals(0, repository.revokeAllAddScore(gameId));

    assertTrue(repository.listAddScore(gameId).isEmpty());
    assertTrue(repository.findActiveBySecret(other.secret()).isPresent());
    assertTrue(repository.findActiveBySecret(session.secret()).isPresent());
  }

  @Test
  void revokeSessionsOfDeletesEverySessionOfTheUserOnly() throws SQLException {
    repository.createSession(userId, inOneHour());
    repository.createSession(userId, null);
    Token otherUser = repository.createSession(insertUser(), inOneHour());

    assertEquals(2, repository.revokeSessionsOf(userId));

    assertTrue(repository.findActiveBySecret(otherUser.secret()).isPresent());
  }

  @Test
  void aOneTimeCodeWorksOnce() {
    Token code = repository.createOneTimeCode(userId, inOneHour());

    assertEquals(Type.ONE_TIME_CODE, code.type());
    assertNull(code.secret());
    assertEquals(8, code.data().length());
    assertTrue(repository.consumeOneTimeCode(userId, code.data()));
    assertFalse(repository.consumeOneTimeCode(userId, code.data()));
  }

  @Test
  void aOneTimeCodeIsNotACredential() {
    Token code = repository.createOneTimeCode(userId, inOneHour());

    assertTrue(repository.findActiveBySecret(code.data()).isEmpty());
  }

  @Test
  void aOneTimeCodeOfAnotherUserOrAWrongCodeIsRejected() throws SQLException {
    Token code = repository.createOneTimeCode(userId, inOneHour());

    assertFalse(repository.consumeOneTimeCode(insertUser(), code.data()));
    assertFalse(repository.consumeOneTimeCode(userId, "wrong-code"));
    assertTrue(repository.consumeOneTimeCode(userId, code.data()));
  }

  @Test
  void anExpiredOneTimeCodeIsRejected() {
    Token code = repository.createOneTimeCode(userId, anHourAgo());

    assertFalse(repository.consumeOneTimeCode(userId, code.data()));
  }

  @Test
  void purgeExpiredDeletesExpiredTokensOfEveryTypeAndKeepsTheRest() {
    Token expiredSession = repository.createSession(userId, anHourAgo());
    Token expiredCode = repository.createOneTimeCode(userId, anHourAgo());
    Token expiredAddScore = repository.createAddScore(gameId, anHourAgo());
    Token liveSession = repository.createSession(userId, inOneHour());
    Token neverExpires = repository.createAddScore(gameId, null);

    assertTrue(repository.purgeExpired() >= 3);

    assertTrue(repository.findById(expiredSession.id()).isEmpty());
    assertTrue(repository.findById(expiredCode.id()).isEmpty());
    assertTrue(repository.findById(expiredAddScore.id()).isEmpty());
    assertTrue(repository.findById(liveSession.id()).isPresent());
    assertTrue(repository.findById(neverExpires.id()).isPresent());
  }

  @Test
  void deletingTheUserDeletesItsTokens() throws SQLException {
    Token session = repository.createSession(userId, inOneHour());

    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement("DELETE FROM `users` WHERE `id` = ?")) {
      statement.setLong(1, userId);
      statement.executeUpdate();
    }

    assertTrue(repository.findById(session.id()).isEmpty());
  }
}
