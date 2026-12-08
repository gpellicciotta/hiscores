package com.pellicciotta.hiscores.server;

import com.pellicciotta.support.app.Version;
import java.io.PrintStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** The command line: {@code start}, {@code test-db-connectivity}, {@code upgrade-repository}, {@code version}, and {@code help}. */
public final class Cli {
  /** Exit code for success. */
  public static final int EXIT_OK = 0;
  /** Exit code for an operational failure. */
  public static final int EXIT_FAILURE = 1;
  /** Exit code for invalid arguments or an unknown action. */
  public static final int EXIT_USAGE = 2;

  private Cli() { }

  /**
   * Builds the usage text.
   *
   * @return the usage text, with every action, option, and environment variable
   */
  public static String helpMessage() {
    StringBuilder text = new StringBuilder();
    text.append(Info.banner()).append("\n\n");
    text.append("A web application and JSON REST API for tracking top scores across games.\n\n");
    text.append("usage: hiscores-server [action] [options]\n\n");
    text.append("actions:\n");
    text.append("  start                  Start the web server (blocks until interrupted)\n");
    text.append("  test-db-connectivity   Check that the database answers\n");
    text.append("  upgrade-repository     Create or upgrade the database schema to the latest version, keeping its data\n");
    text.append("  version                Show the version and copyright\n");
    text.append("  help                   Show this usage text (default)\n\n");
    text.append("options (each also settable through the environment variable shown):\n");
    text.append("  --port=INT             Port to listen on, default 8080 (").append(ServerConfig.envName("port")).append(")\n");
    text.append("  --db-jdbc-url=URL      MariaDB JDBC URL, default jdbc:mariadb://localhost:3306/hiscores (")
        .append(ServerConfig.envName("db-jdbc-url")).append(")\n");
    text.append("  --db-user=STRING       Database user, default hiscores (").append(ServerConfig.envName("db-user")).append(")\n");
    text.append("  --db-password=STRING   Database password, a secret (").append(ServerConfig.envName("db-password")).append(")\n");
    text.append("  --webapp-dir=PATH      Web app directory, default webapp/src (").append(ServerConfig.envName("webapp-dir")).append(")\n");
    text.append("  --admin-dir=PATH       Admin Console directory, default admin (").append(ServerConfig.envName("admin-dir")).append(")\n\n");
    text.append("exit codes:\n");
    text.append("  0  Success\n");
    text.append("  1  Operational error, such as an unreachable database\n");
    text.append("  2  Invalid arguments, unknown action, or invalid option value\n");
    return text.toString();
  }

  /**
   * Runs the command line without terminating the JVM.
   *
   * @param args the command-line arguments: an optional action followed by options
   * @param env the environment variables
   * @param out the standard output stream
   * @param err the standard error stream
   * @return the process exit code
   */
  public static int run(String[] args, Map<String, String> env, PrintStream out, PrintStream err) {
    String action = (args.length == 0 || args[0].startsWith("--")) ? "help" : args[0];
    List<String> options = Arrays.asList(args).subList(args.length == 0 || args[0].startsWith("--") ? 0 : 1, args.length);
    if (action.equals("help") || action.equals("-h")) {
      out.print(helpMessage());
      return EXIT_OK;
    }
    if (action.equals("version")) {
      out.println(Info.banner());
      return EXIT_OK;
    }
    if (!action.equals("start") && !action.equals("test-db-connectivity") && !action.equals("upgrade-repository")) {
      err.println("error: unknown action '" + action + "'; run 'help' for the actions");
      return EXIT_USAGE;
    }
    ServerConfig config;
    try {
      config = ServerConfig.resolve(options, env);
    }
    catch (IllegalArgumentException e) {
      err.println("error: " + e.getMessage());
      return EXIT_USAGE;
    }
    return switch (action) {
      case "start" -> start(config, out);
      case "upgrade-repository" -> upgradeRepository(config, out, err);
      default -> testDatabase(config, out, err);
    };
  }

  private static int upgradeRepository(ServerConfig config, PrintStream out, PrintStream err) {
    try (Connection connection = ConnectionSource.jdbc(config.dbJdbcUrl(), config.dbUser(), config.dbPassword()).open()) {
      SchemaManager schema = new SchemaManager(connection);
      Version before = schema.activeVersion();
      Version after = schema.upgrade();
      if (before != null && before.compareTo(after) == 0) {
        out.println("Repository is up to date at version " + after + ": " + config.dbJdbcUrl());
      }
      else {
        out.println("Repository " + (before == null ? "created" : "upgraded from version " + before) + " at version " + after + ": "
            + config.dbJdbcUrl());
      }
      return EXIT_OK;
    }
    catch (SQLException | RuntimeException e) {
      err.println("error: The repository at " + config.dbJdbcUrl() + " could not be upgraded: " + e.getMessage());
      return EXIT_FAILURE;
    }
  }

  private static int testDatabase(ServerConfig config, PrintStream out, PrintStream err) {
    JdbcDatabaseProbe probe = new JdbcDatabaseProbe(config.dbJdbcUrl(), config.dbUser(), config.dbPassword());
    if (probe.check() == DatabaseStatus.UP) {
      out.println("Database connection OK: " + config.dbJdbcUrl());
      return EXIT_OK;
    }
    err.println("error: Database connection failed for " + config.dbJdbcUrl() + ": " + probe.lastError());
    return EXIT_FAILURE;
  }

  private static int start(ServerConfig config, PrintStream out) {
    out.println(Info.banner());
    out.println("Configuration:");
    out.println(config.describe());
    HiscoresServer server = new HiscoresServer(config, new JdbcDatabaseProbe(config.dbJdbcUrl(), config.dbUser(), config.dbPassword()));
    server.start();
    Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
    out.println("Ready on http://localhost:" + config.port() + "/");
    out.println("Shutdown token (header " + StatusRoutes.SHUTDOWN_TOKEN_HEADER + " of DELETE /api/server): "
        + server.shutdownToken());
    server.awaitStopped();
    return EXIT_OK;
  }
}
