package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.pellicciotta.hiscores.server.SchemaManager.SchemaException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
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
  private Connection connection;
  private SchemaManager schema;

  @BeforeEach
  void setUp() throws SQLException {
    String url = System.getenv("HISCORES_TEST_DB_JDBC_URL");
    assumeTrue(url != null && !url.isBlank(), "HISCORES_TEST_DB_JDBC_URL is not set");
    assumeTrue("true".equals(System.getenv("HISCORES_TEST_DB_ALLOW_DROP")),
        "HISCORES_TEST_DB_ALLOW_DROP=true is not set; this test drops every table of the database");
    connection = ConnectionSource.jdbc(url, System.getenv().getOrDefault("HISCORES_TEST_DB_USER", "hiscores"),
        System.getenv("HISCORES_TEST_DB_PASSWORD")).open();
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
    assertEquals(List.of("0.1.0"), query("SELECT `version` FROM `versions` WHERE `deletion-time` IS NULL"));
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
