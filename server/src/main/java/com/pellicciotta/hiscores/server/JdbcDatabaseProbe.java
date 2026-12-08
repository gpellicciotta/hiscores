package com.pellicciotta.hiscores.server;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** A {@link DatabaseProbe} that connects over JDBC and runs {@code SELECT 1}. */
public final class JdbcDatabaseProbe implements DatabaseProbe {
  private static final int TIMEOUT_SECONDS = 3;

  private final String url;
  private final String user;
  private final String password;
  private volatile String lastError;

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
      return DatabaseStatus.UP;
    }
    catch (SQLException e) {
      lastError = e.getMessage();
      return DatabaseStatus.DOWN;
    }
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
