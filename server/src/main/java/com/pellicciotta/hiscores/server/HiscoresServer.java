package com.pellicciotta.hiscores.server;

import com.pellicciotta.support.http.JdkHttpServerWebServer;
import java.nio.file.Files;

/** The running web server: API routes, the Admin Console at {@code /admin}, and the web app at {@code /}. */
public final class HiscoresServer {
  private final ServerConfig config;
  private final DatabaseProbe probe;
  private JdkHttpServerWebServer webServer;

  /**
   * Creates a server that is not started yet.
   *
   * @param config the resolved settings
   * @param probe the database check that {@code /api/status} reports
   */
  public HiscoresServer(ServerConfig config, DatabaseProbe probe) {
    this.config = config;
    this.probe = probe;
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
    server.add(new ApiHandler(probe, config));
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
