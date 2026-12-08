package com.pellicciotta.hiscores.server;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The resolved settings of the server.
 *
 * <p>Each setting resolves from the first source that provides it: a command-line option, then an environment
 * variable named {@code HISCORES_} plus the upper-case setting name with underscores, then the built-in default.
 * Empty environment variables count as unset. Configuration files are not supported yet.</p>
 *
 * @param port the TCP port to listen on
 * @param dbJdbcUrl the JDBC URL of the MariaDB database
 * @param dbUser the database user
 * @param dbPassword the database password, or {@code null} when none is set; a secret
 * @param webappDir the directory the web app is served from at {@code /}
 * @param adminDir the directory the Admin Console is served from at {@code /admin}
 */
public record ServerConfig(int port, String dbJdbcUrl, String dbUser, String dbPassword, Path webappDir, Path adminDir) {
  private static final String ENV_PREFIX = "HISCORES_";

  /** The setting names in listing order. */
  static final List<String> NAMES = List.of("port", "db-jdbc-url", "db-user", "db-password", "webapp-dir", "admin-dir");

  private static final Map<String, String> DEFAULTS = Map.of(
      "port", "8080",
      "db-jdbc-url", "jdbc:mariadb://localhost:3306/hiscores",
      "db-user", "hiscores",
      "webapp-dir", "webapp/src",
      "admin-dir", "admin");

  /**
   * Resolves the settings.
   *
   * @param options command-line options in {@code --name=value} or {@code --name value} form
   * @param env the environment variables
   * @return the resolved settings
   * @throws IllegalArgumentException when an option is unknown or lacks a value, or a value is invalid
   */
  public static ServerConfig resolve(List<String> options, Map<String, String> env) {
    Map<String, String> cli = parseOptions(options);
    Map<String, String> values = new LinkedHashMap<>();
    for (String name : NAMES) {
      String value = cli.get(name);
      if (value == null) {
        String fromEnv = env.get(envName(name));
        value = (fromEnv == null || fromEnv.isEmpty()) ? DEFAULTS.get(name) : fromEnv;
      }
      values.put(name, value);
    }
    return new ServerConfig(
        parsePort(values.get("port")),
        values.get("db-jdbc-url"),
        values.get("db-user"),
        values.get("db-password"),
        Path.of(values.get("webapp-dir")),
        Path.of(values.get("admin-dir")));
  }

  /**
   * Returns the environment variable that sets a setting.
   *
   * @param name the setting name, such as {@code db-jdbc-url}
   * @return the variable name, such as {@code HISCORES_DB_JDBC_URL}
   */
  public static String envName(String name) {
    return ENV_PREFIX + name.toUpperCase(java.util.Locale.ROOT).replace('-', '_');
  }

  /**
   * Describes the settings, one per line, with the password redacted.
   *
   * @return the listing
   */
  public String describe() {
    StringBuilder text = new StringBuilder();
    text.append("  port: ").append(port).append('\n');
    text.append("  db-jdbc-url: ").append(dbJdbcUrl).append('\n');
    text.append("  db-user: ").append(dbUser).append('\n');
    text.append("  db-password: ").append(dbPassword == null ? "<unset>" : "***").append('\n');
    text.append("  webapp-dir: ").append(webappDir.toString().replace('\\', '/')).append('\n');
    text.append("  admin-dir: ").append(adminDir.toString().replace('\\', '/'));
    return text.toString();
  }

  private static Map<String, String> parseOptions(List<String> options) {
    Map<String, String> parsed = new LinkedHashMap<>();
    for (int i = 0; i < options.size(); i++) {
      String option = options.get(i);
      if (!option.startsWith("--")) {
        throw new IllegalArgumentException("unexpected argument '" + option + "'");
      }
      String name = option.substring(2);
      String value;
      int equals = name.indexOf('=');
      if (equals >= 0) {
        value = name.substring(equals + 1);
        name = name.substring(0, equals);
      }
      else if (i + 1 < options.size()) {
        value = options.get(++i);
      }
      else {
        throw new IllegalArgumentException("option '--" + name + "' needs a value");
      }
      name = name.replace('_', '-');
      if (!NAMES.contains(name)) {
        throw new IllegalArgumentException("unknown option '--" + name + "'");
      }
      parsed.put(name, value);
    }
    return parsed;
  }

  private static int parsePort(String text) {
    try {
      int port = Integer.parseInt(text);
      if (port < 0 || port > 65535) {
        throw new NumberFormatException();
      }
      return port;
    }
    catch (NumberFormatException e) {
      throw new IllegalArgumentException("invalid port '" + text + "': expected a number from 0 to 65535");
    }
  }
}
