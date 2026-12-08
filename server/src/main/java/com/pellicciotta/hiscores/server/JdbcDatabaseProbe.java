package com.pellicciotta.hiscores.server;

import com.pellicciotta.support.app.Version;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

/** A {@link DatabaseProbe} that connects over JDBC, runs {@code SELECT 1}, and reads the active schema version. */
public final class JdbcDatabaseProbe implements DatabaseProbe {
  private static final int TIMEOUT_SECONDS = 3;

  private final String url;
  private final String user;
  private final String password;
  private volatile String lastError;
  private volatile String lastVersion;

  /**
   * Creates a probe.
   *
   * @param url the JDBC URL
   * @param user the database user
   * @param password the database password, or {@code null}
   */
  public JdbcDatabaseProbe(String url, String user, String password) {
    this.url = url;
    this.user = user;
    this.password = password;
  }

  @Override
  public DatabaseStatus check() {
    DriverManager.setLoginTimeout(TIMEOUT_SECONDS);
    try (Connection connection = DriverManager.getConnection(url, user, password);
        Statement statement = connection.createStatement()) {
      statement.setQueryTimeout(TIMEOUT_SECONDS);
      statement.execute("SELECT 1");
      lastError = null;
      lastVersion = readActiveVersion(connection);
      return DatabaseStatus.UP;
    }
    catch (SQLException e) {
      lastError = e.getMessage();
      lastVersion = null;
      return DatabaseStatus.DOWN;
    }
  }

  private static String readActiveVersion(Connection connection) {
    try {
      Version version = new SchemaManager(connection).activeVersion();
      return version == null ? null : version.getVersionString();
    }
    catch (RuntimeException e) { // A database that answers but cannot tell its version is still up
      return null;
    }
  }

  @Override
  public Optional<String> activeVersion() {
    return Optional.ofNullable(lastVersion);
  }

  /**
   * Returns the reason of the last failed check.
   *
   * @return the driver's message, or {@code null} when the last check succeeded or none ran
   */
  public String lastError() {
    return lastError;
  }
}
