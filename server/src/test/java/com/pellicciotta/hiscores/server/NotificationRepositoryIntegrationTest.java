package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.pellicciotta.hiscores.server.NotificationRepository.Notification;
import com.pellicciotta.hiscores.server.NotificationRepository.NotificationNotFoundException;
import com.pellicciotta.hiscores.server.NotificationRepository.Source;
import com.pellicciotta.hiscores.server.NotificationRepository.Type;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs against a MariaDB selected with HISCORES_TEST_DB_JDBC_URL; skipped when it is not set.
 * The test only adds rows for users it creates, so it is safe on a shared development database.
 */
@Tag("slow")
class NotificationRepositoryIntegrationTest {
  private ConnectionSource source;
  private NotificationRepository repository;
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
    repository = new NotificationRepository(source);
    userId = insertUser();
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

  private Notification addInfo(String title) {
    return repository.add(userId, Type.INFO, Source.SCORE_REMOVED, title, "Message of " + title, null);
  }

  @Test
  void addStoresAnUnreadNotificationAndListReturnsItNewestFirst() {
    Notification first = addInfo("first");
    Notification second = repository.add(userId, Type.WARNING, Source.GAME_REMOVED, "second", "Gone.", "/#/games/9");

    assertEquals(Type.WARNING, second.type());
    assertEquals(Source.GAME_REMOVED, second.source());
    assertEquals("/#/games/9", second.actionUrl());
    assertNull(second.readTime());
    assertNotNull(second.creationTime());
    assertEquals(List.of(second.id(), first.id()), repository.list(userId).stream().map(Notification::id).toList());
  }

  @Test
  void listOnlyReturnsTheNotificationsOfTheUser() throws SQLException {
    addInfo("mine");
    long other = insertUser();
    assertTrue(repository.list(other).isEmpty());
  }

  @Test
  void unreadScoreSubmittedNotificationsOfOneGameMergeIntoOne() {
    Notification first = repository.addScoreSubmitted(userId, 7, "Snake", "Nora", 4310, 1);
    assertEquals("New score on Snake", first.title());
    assertEquals("Nora scored 4,310 and took rank 1.", first.message());
    assertEquals("/#/games/7", first.actionUrl());

    Notification second = repository.addScoreSubmitted(userId, 7, "Snake", "Max", 500, 4);
    Notification third = repository.addScoreSubmitted(userId, 7, "Snake", "Eva", 900, 2);

    List<Notification> all = repository.list(userId);
    assertEquals(1, all.size());
    assertEquals(first.id(), second.id());
    assertEquals(first.id(), third.id());
    assertEquals("New scores on Snake", all.get(0).title());
    assertEquals("3 new scores on Snake.", all.get(0).message());
    assertNull(all.get(0).readTime());
  }

  @Test
  void scoreSubmittedNotificationsOfOtherGamesDoNotMerge() {
    repository.addScoreSubmitted(userId, 7, "Snake", "Nora", 10, 1);
    repository.addScoreSubmitted(userId, 8, "Tetris", "Nora", 20, 1);
    assertEquals(2, repository.list(userId).size());
  }

  @Test
  void aReadScoreSubmittedNotificationDoesNotMerge() {
    Notification first = repository.addScoreSubmitted(userId, 7, "Snake", "Nora", 10, 1);
    repository.markRead(userId, first.id());

    Notification second = repository.addScoreSubmitted(userId, 7, "Snake", "Max", 20, 1);

    assertFalse(first.id() == second.id());
    assertEquals(2, repository.list(userId).size());
    assertEquals("Max scored 20 and took rank 1.", second.message());
  }

  @Test
  void otherSourcesNeverMerge() {
    addInfo("a");
    addInfo("a");
    assertEquals(2, repository.list(userId).size());
  }

  @Test
  void addingBeyondTheCapDeletesTheOldestNotification() {
    Notification oldest = addInfo("n-0");
    for (int i = 1; i < NotificationRepository.MAX_PER_USER; i++) {
      addInfo("n-" + i);
    }
    assertEquals(NotificationRepository.MAX_PER_USER, repository.list(userId).size());

    Notification newest = addInfo("n-100");

    List<Notification> all = repository.list(userId);
    assertEquals(NotificationRepository.MAX_PER_USER, all.size());
    assertEquals(newest.id(), all.get(0).id());
    assertTrue(all.stream().noneMatch(n -> n.id() == oldest.id()));
  }

  @Test
  void mergingAtTheCapKeepsEveryNotification() {
    repository.addScoreSubmitted(userId, 7, "Snake", "Nora", 10, 1);
    for (int i = 1; i < NotificationRepository.MAX_PER_USER; i++) {
      addInfo("n-" + i);
    }
    repository.addScoreSubmitted(userId, 7, "Snake", "Max", 20, 1);
    assertEquals(NotificationRepository.MAX_PER_USER, repository.list(userId).size());
  }

  @Test
  void markReadSetsTheReadTimeOnce() {
    Notification added = addInfo("a");
    Notification read = repository.markRead(userId, added.id());
    assertNotNull(read.readTime());
    assertEquals(read.readTime(), repository.markRead(userId, added.id()).readTime());
    assertEquals(read, repository.list(userId).get(0));
  }

  @Test
  void markReadAndDiscardRejectUnknownAndForeignNotifications() throws SQLException {
    Notification mine = addInfo("a");
    long other = insertUser();
    assertThrows(NotificationNotFoundException.class, () -> repository.markRead(other, mine.id()));
    assertThrows(NotificationNotFoundException.class, () -> repository.discard(other, mine.id()));
    assertThrows(NotificationNotFoundException.class, () -> repository.markRead(userId, -1));
    assertEquals(1, repository.list(userId).size());
  }

  @Test
  void discardDeletesOneNotification() {
    Notification a = addInfo("a");
    Notification b = addInfo("b");
    repository.discard(userId, a.id());
    assertEquals(List.of(b.id()), repository.list(userId).stream().map(Notification::id).toList());
    assertThrows(NotificationNotFoundException.class, () -> repository.discard(userId, a.id()));
  }

  @Test
  void clearAllDeletesEveryNotificationOfTheUserOnly() throws SQLException {
    long other = insertUser();
    repository.add(other, Type.INFO, Source.SCORE_REMOVED, "x", "x", null);
    addInfo("a");
    addInfo("b");

    assertEquals(2, repository.clearAll(userId));

    assertTrue(repository.list(userId).isEmpty());
    assertEquals(1, repository.list(other).size());
    assertEquals(0, repository.clearAll(userId));
  }

  @Test
  void deletingTheUserDeletesItsNotifications() throws SQLException {
    addInfo("a");
    try (Connection connection = source.open();
        PreparedStatement statement = connection.prepareStatement("DELETE FROM `users` WHERE `id` = ?")) {
      statement.setLong(1, userId);
      statement.executeUpdate();
    }
    assertTrue(repository.list(userId).isEmpty());
  }
}
