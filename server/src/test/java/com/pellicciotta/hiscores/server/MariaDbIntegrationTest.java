package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs against the MariaDB that {@code devops.py db start} provides; skipped unless HISCORES_TEST_DB_JDBC_URL is set.
 */
@Tag("slow")
class MariaDbIntegrationTest {
  @Test
  void probeReportsUpAgainstTheLocalContainer() {
    String url = System.getenv("HISCORES_TEST_DB_JDBC_URL");
    assumeTrue(url != null && !url.isBlank(), "HISCORES_TEST_DB_JDBC_URL is not set");
    String user = System.getenv().getOrDefault("HISCORES_TEST_DB_USER", "hiscores");
    String password = System.getenv("HISCORES_TEST_DB_PASSWORD");

    DatabaseProbe probe = new JdbcDatabaseProbe(url, user, password);

    assertEquals(DatabaseStatus.UP, probe.check());
  }

  @Test
  void tokensHaveAUniqueSecretColumn() throws SQLException {
    String url = System.getenv("HISCORES_TEST_DB_JDBC_URL");
    assumeTrue(url != null && !url.isBlank(), "HISCORES_TEST_DB_JDBC_URL is not set");
    ConnectionSource source = ConnectionSource.jdbc(url, System.getenv().getOrDefault("HISCORES_TEST_DB_USER", "hiscores"),
        System.getenv("HISCORES_TEST_DB_PASSWORD"));
    try (Connection connection = source.open()) {
      new SchemaManager(connection).setup();
      String sql = "SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() "
          + "AND TABLE_NAME = 'tokens' AND COLUMN_NAME = 'secret' AND NON_UNIQUE = 0";
      try (PreparedStatement statement = connection.prepareStatement(sql); ResultSet rows = statement.executeQuery()) {
        rows.next();
        assertTrue(rows.getInt(1) > 0, "tokens.secret needs a unique index");
      }
    }
  }

  @Test
  void probeReportsTheActiveSchemaVersion() throws SQLException {
    String url = System.getenv("HISCORES_TEST_DB_JDBC_URL");
    assumeTrue(url != null && !url.isBlank(), "HISCORES_TEST_DB_JDBC_URL is not set");
    String user = System.getenv().getOrDefault("HISCORES_TEST_DB_USER", "hiscores");
    String password = System.getenv("HISCORES_TEST_DB_PASSWORD");
    try (Connection connection = ConnectionSource.jdbc(url, user, password).open()) {
      new SchemaManager(connection).setup();
    }
    JdbcDatabaseProbe probe = new JdbcDatabaseProbe(url, user, password);

    assertEquals(DatabaseStatus.UP, probe.check());
    assertEquals(Optional.of(Versions.getCodebaseVersion().getVersionString()), probe.activeVersion());
  }
}
