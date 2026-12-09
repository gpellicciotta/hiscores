package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.pellicciotta.hiscores.server.SchemaManager.SchemaException;
import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Sets up, upgrades, and drops the schema against the MariaDB that {@code devops.py db start} provides.
 *
 * <p>The tests drop every table first, so they run only when {@code HISCORES_TEST_DB_JDBC_URL} is set and
 * {@code HISCORES_TEST_DB_ALLOW_DROP=true} confirms that the database holds nothing worth keeping. Each test leaves the
 * schema set up for the other integration tests.</p>
 */
@Tag("slow")
class MysqlUpgradeIntegrationTest {
  private ConnectionSource source;
  private Connection connection;
  private SchemaManager schema;

  @BeforeEach
  void setUp() throws SQLException {
    String url = System.getenv("HISCORES_TEST_DB_JDBC_URL");
    assumeTrue(url != null && !url.isBlank(), "HISCORES_TEST_DB_JDBC_URL is not set");
    assumeTrue("true".equals(System.getenv("HISCORES_TEST_DB_ALLOW_DROP")),
        "HISCORES_TEST_DB_ALLOW_DROP=true is not set; this test drops every table of the database");
    source = ConnectionSource.jdbc(url, System.getenv().getOrDefault("HISCORES_TEST_DB_USER", "hiscores"),
        System.getenv("HISCORES_TEST_DB_PASSWORD"));
    connection = source.open();
    schema = new SchemaManager(connection);
    schema.drop();
  }

  @AfterEach
  void restoreSchema() throws SQLException {
    if (connection != null) {
      try (Statement statement = connection.createStatement()) {
        statement.execute("DROP TABLE IF EXISTS `stray`");
      }
      schema.drop();
      schema.setup();
      connection.close();
    }
  }

  private List<String> tables() throws SQLException {
    return query("SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE() ORDER BY table_name");
  }

  /** Describes every column, index, and constraint, so two schemas compare equal only when they match in full. */
  private List<String> signature() throws SQLException {
    List<String> lines = new ArrayList<>();
    lines.addAll(query("SELECT CONCAT_WS('|', table_name, ordinal_position, column_name, column_type, is_nullable, "
        + "IFNULL(column_default, 'NULL'), extra, collation_name) FROM information_schema.columns "
        + "WHERE table_schema = DATABASE() AND table_name <> 'versions' ORDER BY table_name, ordinal_position"));
    lines.addAll(query("SELECT CONCAT_WS('|', table_name, index_name, seq_in_index, column_name, non_unique) "
        + "FROM information_schema.statistics WHERE table_schema = DATABASE() ORDER BY table_name, index_name, seq_in_index"));
    lines.addAll(query("SELECT CONCAT_WS('|', table_name, constraint_name, constraint_type) FROM information_schema.table_constraints "
        + "WHERE table_schema = DATABASE() ORDER BY table_name, constraint_name"));
    return lines;
  }

  private List<String> query(String sql) throws SQLException {
    List<String> values = new ArrayList<>();
    try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
      while (rows.next()) {
        values.add(rows.getString(1));
      }
    }
    return values;
  }

  @Test
  void setupCreatesEveryTableAtTheCodebaseVersion() throws SQLException {
    schema.setup();

    assertEquals(List.of("games", "notifications", "scores", "tokens", "users", "versions"), tables());
    assertEquals(Versions.getCodebaseVersion(), schema.activeVersion());
  }

  @Test
  void dropRemovesEveryTableAndLeavesNoActiveVersion() throws SQLException {
    schema.setup();

    schema.drop();

    assertEquals(List.of(), tables());
    assertNull(schema.activeVersion());
  }

  @Test
  void upgradeOfAnEmptyDatabaseCreatesTheSchemaOfSetup() throws SQLException {
    assertEquals(Versions.getCodebaseVersion(), schema.upgrade());
    List<String> upgraded = signature();
    schema.drop();
    schema.setup();

    assertEquals(signature(), upgraded);
    assertTrue(upgraded.size() > 30, "the signature should describe the whole schema");
  }

  @Test
  void upgradeOfACurrentDatabaseKeepsItsRows() throws SQLException {
    schema.setup();
    try (Statement statement = connection.createStatement()) {
      statement.execute("INSERT INTO `users` (`name`, `email`) VALUES ('Ada', 'ada@example.com')");
    }

    assertEquals(Versions.getCodebaseVersion(), schema.upgrade());

    assertEquals(List.of("ada@example.com"), query("SELECT `email` FROM `users`"));
    assertEquals(List.of(Versions.getCodebaseVersion().getVersionString()),
        query("SELECT `version` FROM `versions` WHERE `deletion-time` IS NULL"));
  }

  @Test
  void upgradesAZeroOneDatabaseAndRunsDeleteRestoreAndBatchFlows() throws SQLException {
    assertEquals(Versions.V0_1, schema.upgradeTo(Versions.V0_1));
    assertEquals(Versions.V0_1, schema.activeVersion());

    UserRepository users = new UserRepository(source);
    GameRepository games = new GameRepository(source);
    TokenRepository tokens = new TokenRepository(source);
    NotificationRepository notifications = new NotificationRepository(source);
    HiscoreRepository scores = new HiscoreRepository(source);

    UserRepository.User owner = users.create(1L, "Hilde", "hilde@example.com", List.of("owner"), "UTC");
    UserRepository.User player = users.create(2L, "Otto", "otto@example.com", List.of("owner"), "UTC");
    GameRepository.Game snake = games.create(owner.id(), "Snake", null, 25);
    GameRepository.Game pong = games.create(owner.id(), "Pong", null, 25);
    long legacyDeletedId;
    try (Statement statement = connection.createStatement()) {
      statement.execute("INSERT INTO `scores` (`game-id`, `player-id`, `player-name`, `score`, `deletion-time`) VALUES ("
          + snake.id() + ", " + player.id() + ", 'Otto', 120, '2026-11-20 10:00:00')", Statement.RETURN_GENERATED_KEYS);
      try (ResultSet keys = statement.getGeneratedKeys()) {
        keys.next();
        legacyDeletedId = keys.getLong(1);
      }
    }

    assertEquals(Versions.getCodebaseVersion(), schema.upgrade());
    assertEquals(List.of("0.2.0"), query("SELECT `version` FROM `versions` WHERE `deletion-time` IS NULL"));

    Instant t0 = Instant.parse("2026-11-24T10:00:00Z");
    long ownScoreId = scores.addScore(snake.id(), player.id(), "Otto", 500, t0).scoreId();
    long otherOwnId = scores.addScore(snake.id(), player.id(), "Otto", 300, t0).scoreId();
    games.softDelete(pong.id(), null, t0);

    TokenRepository.Token ownerToken = tokens.createSession(owner.id(), Instant.now().plus(Duration.ofDays(30)));
    TokenRepository.Token playerToken = tokens.createSession(player.id(), Instant.now().plus(Duration.ofDays(30)));
    NotificationRepository.Notification n1 = notifications.add(player.id(), NotificationRepository.Type.INFO,
        NotificationRepository.Source.SCORE_SUBMITTED, "One", "First", null);
    NotificationRepository.Notification n2 = notifications.add(player.id(), NotificationRepository.Type.INFO,
        NotificationRepository.Source.SCORE_REMOVED, "Two", "Second", null);
    NotificationRepository.Notification foreignNote = notifications.add(owner.id(), NotificationRepository.Type.INFO,
        NotificationRepository.Source.GAME_REMOVED, "Foreign", "Third", null);

    ApiRouter router = new ApiRouter(new Authenticator(tokens, users));
    Clock clock = Clock.systemUTC();
    new ScoreRoutes(ScoreRoutes.Store.of(scores, games, users), Notifier.of(notifications), clock).register(router);
    new RecycleBinRoutes(RecycleBinRoutes.Store.of(scores, games), clock).register(router);
    new NotificationRoutes(NotificationRoutes.Store.of(notifications)).register(router);

    // Player deletes own score, sees it in bin, and restores it; cannot restore legacy owner-deleted score.
    RouteFixture.Answer delOwn = dispatch(router, "DELETE", "/api/games/" + snake.id() + "/scores/" + ownScoreId,
        playerToken, null);
    assertEquals(200, delOwn.status, delOwn.body.toString());
    RouteFixture.Answer delOther = dispatch(router, "DELETE", "/api/games/" + snake.id() + "/scores/" + otherOwnId,
        playerToken, null);
    assertEquals(200, delOther.status, delOther.body.toString());
    assertEquals(2, dispatch(router, "GET", "/api/recycle-bin", playerToken, null).array().size());
    assertEquals(4, dispatch(router, "GET", "/api/recycle-bin", ownerToken, null).array().size());
    assertEquals(403, dispatch(router, "POST", "/api/games/" + snake.id() + "/scores/" + legacyDeletedId + "/restore",
        playerToken, null).status);

    // Batch restore with mixed outcomes (one succeeds, one fails).
    RouteFixture.Answer batchRestore = dispatch(router, "POST", "/api/recycle-bin/restore", playerToken,
        "{\"entries\": [{\"type\": \"score\", \"id\": " + ownScoreId + "}, {\"type\": \"score\", \"id\": "
            + legacyDeletedId + "}]}");
    assertEquals(200, batchRestore.status, batchRestore.body.toString());
    assertEquals(1, batchRestore.json().get("scores").getAsInt());
    assertEquals(1, batchRestore.json().getAsJsonArray("failed").size());

    // Batch purge for player and owner.
    RouteFixture.Answer batchPurge = dispatch(router, "POST", "/api/recycle-bin/purge", playerToken,
        "{\"entries\": [{\"type\": \"score\", \"id\": " + otherOwnId + "}, {\"type\": \"game\", \"id\": " + pong.id()
            + "}]}");
    assertEquals(200, batchPurge.status, batchPurge.body.toString());
    assertEquals(1, batchPurge.json().get("scores").getAsInt());
    assertEquals(1, batchPurge.json().getAsJsonArray("failed").size());

    // Batch notifications read and discard with mixed outcomes.
    RouteFixture.Answer batchRead = dispatch(router, "POST", "/api/notifications/read", playerToken,
        "{\"ids\": [" + n1.id() + ", " + foreignNote.id() + "]}");
    assertEquals(200, batchRead.status, batchRead.body.toString());
    assertEquals(1, batchRead.json().getAsJsonArray("read").size());
    assertEquals(1, batchRead.json().getAsJsonArray("failed").size());

    RouteFixture.Answer batchDiscard = dispatch(router, "POST", "/api/notifications/discard", playerToken,
        "{\"ids\": [" + n1.id() + ", " + n2.id() + ", " + foreignNote.id() + "]}");
    assertEquals(200, batchDiscard.status, batchDiscard.body.toString());
    assertEquals(2, batchDiscard.json().getAsJsonArray("discarded").size());
    assertEquals(1, batchDiscard.json().getAsJsonArray("failed").size());
  }

  private static RouteFixture.Answer dispatch(ApiRouter router, String method, String path, TokenRepository.Token token,
      String body) {
    Map<String, String> sent = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    if (token != null) {
      sent.putAll(RouteFixture.bearer(token));
    }
    byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
    Request request = (Request) Proxy.newProxyInstance(Request.class.getClassLoader(), new Class<?>[] {Request.class},
        (proxy, call, args) -> switch (call.getName()) {
          case "getMethod" -> method;
          case "getRequestURI" -> path;
          case "getQueryString" -> null;
          case "getHeader" -> sent.get((String) args[0]);
          case "getInputStream" -> (InputStream) new ByteArrayInputStream(bytes);
          default -> throw new UnsupportedOperationException(call.getName());
        });
    RouteFixture.Answer answer = new RouteFixture.Answer();
    Response response = (Response) Proxy.newProxyInstance(Response.class.getClassLoader(),
        new Class<?>[] {Response.class}, (proxy, call, args) -> {
          switch (call.getName()) {
            case "setStatus" -> answer.status = (Integer) args[0];
            case "setHeader" -> answer.headers.put((String) args[0], (String) args[1]);
            case "setContentLength" -> { }
            case "getOutputStream" -> {
              return (OutputStream) answer.body;
            }
            default -> throw new UnsupportedOperationException(call.getName());
          }
          return null;
        });
    assertTrue(router.dispatch(request, response));
    return answer;
  }

  @Test
  void upgradeRefusesADatabaseWithTablesButNoVersion() throws SQLException {
    try (Statement statement = connection.createStatement()) {
      statement.execute("CREATE TABLE `stray` (`id` INT)");
    }

    SchemaException failure = assertThrows(SchemaException.class, schema::upgrade);

    assertTrue(failure.getMessage().contains("records no active version"), failure.getMessage());
    assertEquals(List.of("stray"), tables());
  }

  @Test
  void upgradeRefusesADatabaseNewerThanTheCodebase() throws SQLException {
    schema.setup();
    try (Statement statement = connection.createStatement()) {
      statement.execute("UPDATE `versions` SET `deletion-time` = CURRENT_TIMESTAMP");
      statement.execute("INSERT INTO `versions` (`version`, `major-version`, `minor-version`, `patch-version`) VALUES ('9.0.0', 9, 0, 0)");
    }

    SchemaException failure = assertThrows(SchemaException.class, schema::upgrade);

    assertTrue(failure.getMessage().contains("newer than the supported version"), failure.getMessage());
  }
}
