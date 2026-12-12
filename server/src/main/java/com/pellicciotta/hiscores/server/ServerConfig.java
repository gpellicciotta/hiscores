package com.pellicciotta.hiscores.server;

import java.nio.file.Path;
import java.util.ArrayList;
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
 * @param corsAllowedOrigins the origins allowed to call the API from a browser; empty allows none
 * @param rateLimitPerMinute the requests a client address may make to the API in one minute
 * @param minClientVersions the minimum {@code Client-Version} per client name; a client below it gets 426
 * @param authBaseUrl the origin of Auth, the sign-in service
 * @param authAppName the name of this application in Auth
 * @param authAppSecret the secret of this application in Auth, or {@code null} when none is set; a secret
 * @param environment {@code production}, {@code test}, or {@code development}, as {@code GET /api/status} reports it
 * @param baseUrl the public URL of the API, as {@code GET /api/status} reports it
 * @param changelogFile the {@code CHANGELOG.md} that {@code GET /api/changelog} serves
 * @param reviewSessionToken the session token that a review instance hands to the web app at
 *     {@code GET /__review/session}, or {@code null} outside a review instance; a secret, refused in production
 */
public record ServerConfig(int port, String dbJdbcUrl, String dbUser, String dbPassword, Path webappDir, Path adminDir,
    List<String> corsAllowedOrigins, int rateLimitPerMinute, Map<String, String> minClientVersions,
    String authBaseUrl, String authAppName, String authAppSecret, String environment, String baseUrl,
    Path changelogFile, String reviewSessionToken) {
  private static final String ENV_PREFIX = "HISCORES_";
  private static final int DEFAULT_RATE_LIMIT_PER_MINUTE = 120;
  private static final String DEFAULT_AUTH_BASE_URL = "https://auth.pellicciotta.com";
  private static final String DEFAULT_AUTH_APP_NAME = "hiscores";
  private static final String DEFAULT_ENVIRONMENT = "development";
  private static final Path DEFAULT_CHANGELOG_FILE = Path.of("CHANGELOG.md");
  private static final List<String> ENVIRONMENTS = List.of("production", "test", "development");

  /** The setting names in listing order. */
  static final List<String> NAMES = List.of("port", "db-jdbc-url", "db-user", "db-password", "webapp-dir", "admin-dir",
      "cors-allowed-origins", "rate-limit-per-minute", "min-client-versions", "auth-base-url", "auth-app-name",
      "auth-app-secret", "environment", "base-url", "changelog-file", "review-session-token");

  private static final Map<String, String> DEFAULTS = Map.ofEntries(
      Map.entry("port", "8080"),
      Map.entry("db-jdbc-url", "jdbc:mariadb://localhost:3306/hiscores"),
      Map.entry("db-user", "hiscores"),
      Map.entry("webapp-dir", "webapp/src"),
      Map.entry("admin-dir", "admin"),
      Map.entry("cors-allowed-origins", ""),
      Map.entry("rate-limit-per-minute", "120"),
      Map.entry("min-client-versions", ""),
      Map.entry("auth-base-url", DEFAULT_AUTH_BASE_URL),
      Map.entry("auth-app-name", DEFAULT_AUTH_APP_NAME),
      Map.entry("environment", DEFAULT_ENVIRONMENT),
      Map.entry("changelog-file", "CHANGELOG.md"));

  /**
   * Copies the lists and maps, so the record stays immutable, and checks the values.
   *
   * @throws IllegalArgumentException when the environment is unknown, or a review session token is set in production
   */
  public ServerConfig {
    corsAllowedOrigins = List.copyOf(corsAllowedOrigins);
    minClientVersions = Map.copyOf(minClientVersions);
    if (!ENVIRONMENTS.contains(environment)) {
      throw new IllegalArgumentException("invalid environment '" + environment + "': expected production, test, or development");
    }
    if (baseUrl == null || baseUrl.isBlank()) {
      baseUrl = "http://localhost:" + port + "/api";
    }
    if (changelogFile == null) {
      changelogFile = DEFAULT_CHANGELOG_FILE;
    }
    if (reviewSessionToken != null && reviewSessionToken.isEmpty()) {
      reviewSessionToken = null;
    }
    if (reviewSessionToken != null && environment.equals("production")) {
      throw new IllegalArgumentException("review-session-token is only for local review instances, not for production");
    }
  }

  /**
   * Creates settings with the default status details: the {@code development} environment, a base URL on localhost,
   * and the {@code CHANGELOG.md} of the working directory.
   *
   * @param port the TCP port to listen on
   * @param dbJdbcUrl the JDBC URL of the MariaDB database
   * @param dbUser the database user
   * @param dbPassword the database password, or {@code null}
   * @param webappDir the directory the web app is served from
   * @param adminDir the directory the Admin Console is served from
   * @param corsAllowedOrigins the origins allowed to call the API from a browser
   * @param rateLimitPerMinute the requests a client address may make to the API in one minute
   * @param minClientVersions the minimum {@code Client-Version} per client name
   * @param authBaseUrl the origin of Auth
   * @param authAppName the name of this application in Auth
   * @param authAppSecret the secret of this application in Auth, or {@code null}
   */
  public ServerConfig(int port, String dbJdbcUrl, String dbUser, String dbPassword, Path webappDir, Path adminDir,
      List<String> corsAllowedOrigins, int rateLimitPerMinute, Map<String, String> minClientVersions,
      String authBaseUrl, String authAppName, String authAppSecret) {
    this(port, dbJdbcUrl, dbUser, dbPassword, webappDir, adminDir, corsAllowedOrigins, rateLimitPerMinute,
        minClientVersions, authBaseUrl, authAppName, authAppSecret, DEFAULT_ENVIRONMENT, null, null, null);
  }

  /**
   * Returns a copy of the settings that serves another changelog.
   *
   * @param file the {@code CHANGELOG.md} to serve, or {@code null} for the one of the working directory
   * @return the copy
   */
  public ServerConfig withChangelogFile(Path file) {
    return new ServerConfig(port, dbJdbcUrl, dbUser, dbPassword, webappDir, adminDir, corsAllowedOrigins,
        rateLimitPerMinute, minClientVersions, authBaseUrl, authAppName, authAppSecret, environment, baseUrl, file,
        reviewSessionToken);
  }

  /**
   * Returns a copy of the settings with another review session token.
   *
   * @param token the session token a review instance hands to the web app, or {@code null} for none
   * @return the copy
   * @throws IllegalArgumentException when a token is set in production
   */
  public ServerConfig withReviewSessionToken(String token) {
    return new ServerConfig(port, dbJdbcUrl, dbUser, dbPassword, webappDir, adminDir, corsAllowedOrigins,
        rateLimitPerMinute, minClientVersions, authBaseUrl, authAppName, authAppSecret, environment, baseUrl,
        changelogFile, token);
  }

  /**
   * Creates settings with the default Auth connection: the production Auth, the application {@code hiscores}, and no
   * secret.
   *
   * @param port the TCP port to listen on
   * @param dbJdbcUrl the JDBC URL of the MariaDB database
   * @param dbUser the database user
   * @param dbPassword the database password, or {@code null}
   * @param webappDir the directory the web app is served from
   * @param adminDir the directory the Admin Console is served from
   * @param corsAllowedOrigins the origins allowed to call the API from a browser
   * @param rateLimitPerMinute the requests a client address may make to the API in one minute
   * @param minClientVersions the minimum {@code Client-Version} per client name
   */
  public ServerConfig(int port, String dbJdbcUrl, String dbUser, String dbPassword, Path webappDir, Path adminDir,
      List<String> corsAllowedOrigins, int rateLimitPerMinute, Map<String, String> minClientVersions) {
    this(port, dbJdbcUrl, dbUser, dbPassword, webappDir, adminDir, corsAllowedOrigins, rateLimitPerMinute,
        minClientVersions, DEFAULT_AUTH_BASE_URL, DEFAULT_AUTH_APP_NAME, null);
  }

  /**
   * Creates settings with the default request policies: no CORS origins, 120 requests a minute, no minimum versions.
   *
   * @param port the TCP port to listen on
   * @param dbJdbcUrl the JDBC URL of the MariaDB database
   * @param dbUser the database user
   * @param dbPassword the database password, or {@code null}
   * @param webappDir the directory the web app is served from
   * @param adminDir the directory the Admin Console is served from
   */
  public ServerConfig(int port, String dbJdbcUrl, String dbUser, String dbPassword, Path webappDir, Path adminDir) {
    this(port, dbJdbcUrl, dbUser, dbPassword, webappDir, adminDir, List.of(), DEFAULT_RATE_LIMIT_PER_MINUTE, Map.of());
  }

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
        Path.of(values.get("admin-dir")),
        parseOrigins(values.get("cors-allowed-origins")),
        parseRateLimit(values.get("rate-limit-per-minute")),
        parseMinClientVersions(values.get("min-client-versions")),
        values.get("auth-base-url"),
        values.get("auth-app-name"),
        values.get("auth-app-secret"),
        values.get("environment"),
        values.get("base-url"),
        Path.of(values.get("changelog-file")),
        values.get("review-session-token"));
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
   * Describes the settings, one per line, with the secrets redacted.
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
    text.append("  admin-dir: ").append(adminDir.toString().replace('\\', '/')).append('\n');
    text.append("  cors-allowed-origins: ").append(String.join(",", corsAllowedOrigins)).append('\n');
    text.append("  rate-limit-per-minute: ").append(rateLimitPerMinute).append('\n');
    text.append("  min-client-versions: ").append(minClientVersions.entrySet().stream()
        .sorted(Map.Entry.comparingByKey()).map(entry -> entry.getKey() + "=" + entry.getValue())
        .collect(java.util.stream.Collectors.joining(","))).append('\n');
    text.append("  auth-base-url: ").append(authBaseUrl).append('\n');
    text.append("  auth-app-name: ").append(authAppName).append('\n');
    text.append("  auth-app-secret: ").append(authAppSecret == null ? "<unset>" : "***").append('\n');
    text.append("  environment: ").append(environment).append('\n');
    text.append("  base-url: ").append(baseUrl).append('\n');
    text.append("  changelog-file: ").append(changelogFile.toString().replace('\\', '/')).append('\n');
    text.append("  review-session-token: ").append(reviewSessionToken == null ? "<unset>" : "***");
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

  private static List<String> parseOrigins(String text) {
    List<String> origins = new ArrayList<>();
    for (String part : text.split(",")) {
      String origin = part.trim();
      if (!origin.isEmpty()) {
        origins.add(origin);
      }
    }
    return origins;
  }

  private static int parseRateLimit(String text) {
    try {
      int limit = Integer.parseInt(text);
      if (limit < 1) {
        throw new NumberFormatException();
      }
      return limit;
    }
    catch (NumberFormatException e) {
      throw new IllegalArgumentException("invalid rate-limit-per-minute '" + text + "': expected a positive number");
    }
  }

  private static Map<String, String> parseMinClientVersions(String text) {
    Map<String, String> minimums = new LinkedHashMap<>();
    for (String part : text.split(",")) {
      String entry = part.trim();
      if (entry.isEmpty()) {
        continue;
      }
      int equals = entry.indexOf('=');
      String name = equals < 0 ? "" : entry.substring(0, equals).trim();
      String version = equals < 0 ? "" : entry.substring(equals + 1).trim();
      if (name.isEmpty() || ClientVersionPolicy.parseVersion(version) == null) {
        throw new IllegalArgumentException(
            "invalid min-client-versions entry '" + entry + "': expected {{client-name}}={{major.minor.patch}}");
      }
      minimums.put(name, version);
    }
    return minimums;
  }
}
