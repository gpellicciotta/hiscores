package com.pellicciotta.hiscores.server;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Installs the MariaDB schema from the bundled {@code schema.sql}. Installing again changes nothing. */
public final class SchemaInstaller {
  /** The version that the schema script records in the {@code versions} table. */
  public static final String SCHEMA_VERSION = "1.0.0";

  private static final String RESOURCE = "/schema.sql";

  private SchemaInstaller() {
  }

  /**
   * Runs the schema script on a connection.
   *
   * @param connection the connection to use; the caller closes it
   * @throws SQLException when a statement fails
   */
  public static void install(Connection connection) throws SQLException {
    try (Statement statement = connection.createStatement()) {
      for (String sql : statements(script())) {
        statement.execute(sql);
      }
    }
  }

  /**
   * Returns the text of the bundled schema script.
   *
   * @return the script
   * @throws IllegalStateException when the resource is missing or unreadable
   */
  static String script() {
    try (InputStream in = SchemaInstaller.class.getResourceAsStream(RESOURCE)) {
      if (in == null) {
        throw new IllegalStateException("missing resource " + RESOURCE);
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
    catch (IOException e) {
      throw new IllegalStateException("cannot read resource " + RESOURCE, e);
    }
  }

  /**
   * Splits a script into statements: comment lines are dropped, and semicolons end statements.
   *
   * @param script the script text; it must not hold a semicolon inside a literal
   * @return the statements without their terminating semicolons
   */
  static List<String> statements(String script) {
    StringBuilder text = new StringBuilder();
    for (String line : script.split("\\R")) {
      if (!line.stripLeading().startsWith("--")) {
        text.append(line).append('\n');
      }
    }
    List<String> statements = new ArrayList<>();
    for (String part : text.toString().split(";")) {
      String statement = part.strip();
      if (!statement.isEmpty()) {
        statements.add(statement);
      }
    }
    return statements;
  }
}
