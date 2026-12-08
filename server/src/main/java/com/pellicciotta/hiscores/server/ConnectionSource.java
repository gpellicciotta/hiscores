package com.pellicciotta.hiscores.server;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** Opens database connections. Callers close each connection they open. */
@FunctionalInterface
public interface ConnectionSource {
  /**
   * Opens a connection.
   *
   * @return a new connection
   * @throws SQLException when the connection fails
   */
  Connection open() throws SQLException;

  /**
   * Creates a source that connects over JDBC with the session time zone set to UTC.
   *
   * @param url the JDBC URL
   * @param user the database user
   * @param password the database password, or {@code null}
   * @return the source
   */
  static ConnectionSource jdbc(String url, String user, String password) {
    return () -> {
      Connection connection = DriverManager.getConnection(url, user, password);
      try (Statement statement = connection.createStatement()) {
        statement.execute("SET time_zone = '+00:00'");
      }
      catch (SQLException e) {
        connection.close();
        throw e;
      }
      return connection;
    };
  }
}
