package com.pellicciotta.hiscores.server;

import com.pellicciotta.support.http.JdkHttpServerWebServer;
import java.nio.file.Files;
import java.time.Clock;

/** The running web server: API routes, the Admin Console at {@code /admin}, and the web app at {@code /}. */
public final class HiscoresServer {
  private final ServerConfig config;
  private final DatabaseProbe probe;
  private final AuthGateway gateway;
  private final AuthTokenRoutes.Store store;
  private final Clock clock;
  private JdkHttpServerWebServer webServer;

  /**
   * Creates a server that is not started yet.
   *
   * @param config the resolved settings
   * @param probe the database check that {@code /api/status} reports
   */
  public HiscoresServer(ServerConfig config, DatabaseProbe probe) {
    this(config, probe, AuthGateway.rest(config.authBaseUrl(), config.authAppName(), config.authAppSecret()),
        databaseStore(config), Clock.systemUTC());
  }

  /**
   * Creates a server that is not started yet, with its own sign-in service and storage.
   *
   * @param config the resolved settings
   * @param probe the database check that {@code /api/status} reports
   * @param gateway validates the authorization codes of Auth
   * @param store the users and tokens that sign-in and authentication use
   * @param clock tells the current time, which sets the expiry of passcodes and sessions
   */
  HiscoresServer(ServerConfig config, DatabaseProbe probe, AuthGateway gateway, AuthTokenRoutes.Store store,
      Clock clock) {
    this.config = config;
    this.probe = probe;
    this.gateway = gateway;
    this.store = store;
    this.clock = clock;
  }

  private static AuthTokenRoutes.Store databaseStore(ServerConfig config) {
    ConnectionSource source = ConnectionSource.jdbc(config.dbJdbcUrl(), config.dbUser(), config.dbPassword());
    return AuthTokenRoutes.Store.of(new UserRepository(source), new TokenRepository(source));
  }

  /**
   * Starts listening on the configured port. Handlers are tried in order, so API routes win over the Admin Console,
   * and the Admin Console wins over the web app's index fallback, which answers any extensionless path.
   *
   * @throws IllegalStateException when the server already runs
   */
  public synchronized void start() {
    if (webServer != null) {
      throw new IllegalStateException("Already started");
    }
    JdkHttpServerWebServer server = new JdkHttpServerWebServer(config.port());
    Authenticator authenticator = new Authenticator(secret -> store.findActiveBySecret(secret).orElse(null),
        id -> store.findUserById(id).orElse(null), clock);
    server.add(new ApiHandler(probe, config, authenticator, new AuthTokenRoutes(gateway, store, clock)));
    if (Files.isDirectory(config.adminDir())) {
      server.add(new WebAppHandler(config.adminDir(), "/admin"));
    }
    server.add(new WebAppHandler(config.webappDir(), null));
    server.start();
    webServer = server;
  }

  /** Stops the server; does nothing when it is not running. */
  public synchronized void stop() {
    if (webServer != null) {
      webServer.shutDown();
      webServer = null;
    }
  }
}
