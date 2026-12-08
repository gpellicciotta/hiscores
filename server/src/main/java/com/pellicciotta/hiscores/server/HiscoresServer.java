package com.pellicciotta.hiscores.server;

import com.pellicciotta.support.http.JdkHttpServerWebServer;
import java.nio.file.Files;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The running web server: API routes, the Admin Console at {@code /admin}, and the web app at {@code /}. */
public final class HiscoresServer {
  private final ServerConfig config;
  private final DatabaseProbe probe;
  private final AuthGateway gateway;
  private final AuthTokenRoutes.Store store;
  private final UserRoutes.Store userStore;
  private final TokenAdminRoutes.Store tokenStore;
  private final GameRoutes.Store gameStore;
  private final AddScoreTokenRoutes.Store addScoreStore;
  private final ScoreRoutes.Store scoreStore;
  private final RecycleBinRoutes.Store recycleBinStore;
  private final NotificationRoutes.Store notificationStore;
  private final Notifier notifier;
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
        ConnectionSource.jdbc(config.dbJdbcUrl(), config.dbUser(), config.dbPassword()), Clock.systemUTC());
  }

  private HiscoresServer(ServerConfig config, DatabaseProbe probe, AuthGateway gateway, ConnectionSource source,
      Clock clock) {
    this(config, probe, gateway, new UserRepository(source), new TokenRepository(source),
        GameRoutes.Store.of(new GameRepository(source), new NotificationRepository(source)),
        AddScoreTokenRoutes.Store.of(new GameRepository(source), new TokenRepository(source)),
        ScoreRoutes.Store.of(new HiscoreRepository(source), new GameRepository(source), new UserRepository(source)),
        RecycleBinRoutes.Store.of(new HiscoreRepository(source), new GameRepository(source)),
        NotificationRoutes.Store.of(new NotificationRepository(source)),
        Notifier.of(new NotificationRepository(source)), clock);
  }

  private HiscoresServer(ServerConfig config, DatabaseProbe probe, AuthGateway gateway, UserRepository users,
      TokenRepository tokens, GameRoutes.Store games, AddScoreTokenRoutes.Store addScoreTokens,
      ScoreRoutes.Store scores, RecycleBinRoutes.Store recycleBin, NotificationRoutes.Store notifications,
      Notifier notifier, Clock clock) {
    this(config, probe, gateway, AuthTokenRoutes.Store.of(users, tokens), UserRoutes.Store.of(users, tokens),
        TokenAdminRoutes.Store.of(tokens), games, addScoreTokens, scores, recycleBin, notifications, notifier, clock);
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
    this(config, probe, gateway, store, null, null, null, null, null, null, null, null, clock);
  }

  /**
   * Creates a server that is not started yet, with its own sign-in service and in-memory scores.
   *
   * @param config the resolved settings
   * @param probe the database check that {@code /api/status} reports
   * @param gateway validates the authorization codes of Auth
   * @param store the users and tokens that sign-in and authentication use
   * @param scoreStore the games and scores that the score routes use
   * @param notifier tells game owners and players about scores
   * @param clock tells the current time, which sets the expiry of passcodes and sessions
   */
  HiscoresServer(ServerConfig config, DatabaseProbe probe, AuthGateway gateway, AuthTokenRoutes.Store store,
      ScoreRoutes.Store scoreStore, Notifier notifier, Clock clock) {
    this(config, probe, gateway, store, null, null, null, null, scoreStore, null, null, notifier, clock);
  }

  /**
   * Creates a server that is not started yet, with its own sign-in service and in-memory notifications.
   *
   * @param config the resolved settings
   * @param probe the database check that {@code /api/status} reports
   * @param gateway validates the authorization codes of Auth
   * @param store the users and tokens that sign-in and authentication use
   * @param notificationStore the notifications that the notification routes use
   * @param clock tells the current time, which sets the expiry of passcodes and sessions
   */
  HiscoresServer(ServerConfig config, DatabaseProbe probe, AuthGateway gateway, AuthTokenRoutes.Store store,
      NotificationRoutes.Store notificationStore, Clock clock) {
    this(config, probe, gateway, store, null, null, null, null, null, null, notificationStore, null, clock);
  }

  private HiscoresServer(ServerConfig config, DatabaseProbe probe, AuthGateway gateway, AuthTokenRoutes.Store store,
      UserRoutes.Store userStore, TokenAdminRoutes.Store tokenStore, GameRoutes.Store gameStore,
      AddScoreTokenRoutes.Store addScoreStore, ScoreRoutes.Store scoreStore, RecycleBinRoutes.Store recycleBinStore,
      NotificationRoutes.Store notificationStore, Notifier notifier, Clock clock) {
    this.config = config;
    this.probe = probe;
    this.gateway = gateway;
    this.store = store;
    this.userStore = userStore;
    this.tokenStore = tokenStore;
    this.gameStore = gameStore;
    this.addScoreStore = addScoreStore;
    this.scoreStore = scoreStore;
    this.recycleBinStore = recycleBinStore;
    this.notificationStore = notificationStore;
    this.notifier = notifier;
    this.clock = clock;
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
    List<Consumer<ApiRouter>> routeGroups = new ArrayList<>();
    routeGroups.add(new AuthTokenRoutes(gateway, store, clock)::register);
    if (userStore != null) {
      routeGroups.add(new UserRoutes(userStore, clock)::register);
    }
    if (tokenStore != null) {
      routeGroups.add(new TokenAdminRoutes(tokenStore, clock)::register);
    }
    if (gameStore != null) {
      routeGroups.add(new GameRoutes(gameStore, clock)::register);
    }
    if (addScoreStore != null) {
      routeGroups.add(new AddScoreTokenRoutes(addScoreStore, clock)::register);
    }
    if (scoreStore != null) {
      routeGroups.add(new ScoreRoutes(scoreStore, notifier, clock)::register);
    }
    if (recycleBinStore != null) {
      routeGroups.add(new RecycleBinRoutes(recycleBinStore, clock)::register);
    }
    if (notificationStore != null) {
      routeGroups.add(new NotificationRoutes(notificationStore)::register);
    }
    server.add(new ApiHandler(probe, config, authenticator, routeGroups));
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
