package com.pellicciotta.hiscores.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.pellicciotta.hiscores.server.ChangelogParser.Release;
import com.pellicciotta.hiscores.server.LogBuffer.Entry;
import com.pellicciotta.hiscores.server.LogBuffer.Severity;
import com.pellicciotta.support.http.Response;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * The operations routes of the REST API: {@code GET /api/status}, {@code GET /api/changelog},
 * {@code DELETE /api/server}, and {@code GET /api/logs}.
 *
 * <p>The status and the changelog are public. The shutdown and the log list need the Admin role, and the shutdown
 * needs the start-up shutdown token in the {@code X-Shutdown-Token} header too. While the server stops, the API answers
 * {@code 503 server-stopping}, except for the status, which then reports {@code stopping}.</p>
 */
public final class StatusRoutes {
  /** The header that carries the shutdown token. */
  public static final String SHUTDOWN_TOKEN_HEADER = "X-Shutdown-Token";
  /** The pause between the {@code 202} answer of the shutdown and the stop, so the answer reaches the client. */
  public static final Duration DEFAULT_SHUTDOWN_DELAY = Duration.ofMillis(500);

  private static final System.Logger LOG = System.getLogger("hiscores.server");
  private static final long DATABASE_CACHE_MILLIS = 5_000;
  private static final List<String> ADMIN = List.of(UserRepository.REALM_ADMIN);

  /** The life cycle of the server, as {@code GET /api/status} reports it. */
  public enum State {
    /** The server is not listening yet. */
    STARTING("starting"),
    /** The server answers requests. */
    RUNNING("running"),
    /** The server refuses new requests and is about to stop. */
    STOPPING("stopping"),
    /** The server has stopped. */
    STOPPED("stopped");

    private final String wire;

    State(String wire) {
      this.wire = wire;
    }

    /**
     * Returns the name on the wire.
     *
     * @return the lower-case name
     */
    public String wire() {
      return wire;
    }
  }

  private final DatabaseProbe probe;
  private final ServerConfig config;
  private final LongSupplier sessionCount;
  private final LogBuffer logs;
  private final String shutdownToken;
  private final Runnable shutdown;
  private final Instant startTime = Instant.now();
  private volatile State state = State.STARTING;
  private volatile Duration shutdownDelay = DEFAULT_SHUTDOWN_DELAY;
  private volatile DatabaseSnapshot cachedDatabase;
  private volatile long cachedAt;

  /**
   * Creates the routes.
   *
   * @param probe the database check that the status reports
   * @param config the settings that hold the environment, the base URL, the changelog file, and the minimum versions
   * @param sessionCount counts the sessions that have not expired, for admin callers of the status
   * @param logs the log entries of the server
   * @param shutdownToken the secret that a shutdown request must send
   * @param shutdown stops the server; it runs after the shutdown delay
   */
  public StatusRoutes(DatabaseProbe probe, ServerConfig config, LongSupplier sessionCount, LogBuffer logs,
      String shutdownToken, Runnable shutdown) {
    this.probe = probe;
    this.config = config;
    this.sessionCount = sessionCount;
    this.logs = logs;
    this.shutdownToken = shutdownToken;
    this.shutdown = shutdown;
  }

  /**
   * Creates routes for a handler that has no sessions, no log entries, and a shutdown that only marks the state.
   *
   * @param probe the database check that the status reports
   * @param config the settings
   * @return the routes, in the state {@code running}
   */
  static StatusRoutes standalone(DatabaseProbe probe, ServerConfig config) {
    StatusRoutes[] holder = new StatusRoutes[1];
    holder[0] = new StatusRoutes(probe, config, () -> 0, new LogBuffer(1), randomToken(),
        () -> holder[0].state(State.STOPPED));
    holder[0].state(State.RUNNING);
    return holder[0];
  }

  /**
   * Creates a random secret for a shutdown token.
   *
   * @return 32 random bytes as 64 hexadecimal digits
   */
  public static String randomToken() {
    byte[] bytes = new byte[32];
    new java.security.SecureRandom().nextBytes(bytes);
    return java.util.HexFormat.of().formatHex(bytes);
  }

  /**
   * Returns the state of the server.
   *
   * @return the state
   */
  public State state() {
    return state;
  }

  /**
   * Sets the state of the server.
   *
   * @param newState the state
   */
  public void state(State newState) {
    state = newState;
  }

  /**
   * Sets the pause between the {@code 202} answer of the shutdown and the stop.
   *
   * @param delay the pause
   */
  public void shutdownDelay(Duration delay) {
    shutdownDelay = delay;
  }

  /**
   * Registers the four routes.
   *
   * @param router the router that serves them
   */
  public void register(ApiRouter router) {
    router.register("GET", "/api/status", "Get the health, uptime, and database status", List.of(), this::status);
    router.register("GET", "/api/changelog", "Get the release notes of the server", List.of(), this::changelog);
    router.register("DELETE", "/api/server", "Shut the server down gracefully", ADMIN, this::shutDown);
    router.register("GET", "/api/logs", "List the recent in-memory log entries", ADMIN, this::listLogs);
  }

  private void status(ApiRequest request, Response response) {
    DatabaseSnapshot database = database();
    boolean connected = database.status() == DatabaseStatus.UP;
    long uptimeMillis = Duration.between(startTime, Instant.now()).toMillis();
    JsonObject body = new JsonObject();
    body.addProperty("name", Info.NAME);
    body.addProperty("version", Info.version());
    body.addProperty("build-time", Info.buildTime());
    body.addProperty("description", Info.DESCRIPTION);
    body.addProperty("environment", config.environment());
    body.addProperty("base-url", config.baseUrl());
    body.addProperty("status", state.wire());
    body.addProperty("repository-status", connected ? "connected" : "not connected");
    body.add("repository-version", connected && database.version() != null ? new JsonPrimitive(database.version()) : JsonNull.INSTANCE);
    body.addProperty("uptime-millis", uptimeMillis);
    body.addProperty("uptime", describeUptime(uptimeMillis));
    JsonObject minimums = new JsonObject();
    new java.util.TreeMap<>(config.minClientVersions()).forEach(minimums::addProperty);
    body.add("min-client-versions", minimums);
    if (request.caller().isAdmin()) {
      body.add("logged-in-session-count", sessionCountJson());
    }
    ApiRouter.writeJson(response, 200, body);
  }

  private JsonElement sessionCountJson() {
    try {
      return new JsonPrimitive(sessionCount.getAsLong());
    }
    catch (RuntimeException e) {
      LOG.log(System.Logger.Level.WARNING, "The session count is not available", e);
      return JsonNull.INSTANCE;
    }
  }

  private void changelog(ApiRequest request, Response response) {
    Optional<List<Release>> releases = ChangelogParser.read(config.changelogFile());
    if (releases.isEmpty()) {
      throw new ApiException(404, "no-changelog", "This server has no changelog");
    }
    ApiRouter.writeJson(response, 200, ChangelogParser.toJson(releases.get()));
  }

  private void shutDown(ApiRequest request, Response response) {
    Authenticator.requireAdmin(request.caller());
    String sent = request.header(SHUTDOWN_TOKEN_HEADER);
    if (sent == null || !MessageDigest.isEqual(sent.getBytes(StandardCharsets.UTF_8),
        shutdownToken.getBytes(StandardCharsets.UTF_8))) {
      throw new ApiException(401, "unauthorized", "The shutdown token is missing or wrong");
    }
    state = State.STOPPING;
    LOG.log(System.Logger.Level.INFO, "Shutdown requested by user " + request.caller().userId());
    Duration delay = shutdownDelay;
    Thread stopper = new Thread(() -> {
      try {
        Thread.sleep(delay.toMillis());
      }
      catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      shutdown.run();
    }, "hiscores-shutdown");
    stopper.setDaemon(true);
    stopper.start();
    JsonObject body = new JsonObject();
    body.addProperty("status", State.STOPPING.wire());
    ApiRouter.writeJson(response, 202, body);
  }

  private void listLogs(ApiRequest request, Response response) {
    Authenticator.requireAdmin(request.caller());
    String level = request.queryParameter("level");
    Severity minimum = null;
    if (level != null && !level.isEmpty()) {
      try {
        minimum = Severity.fromWire(level);
      }
      catch (IllegalArgumentException e) {
        throw new ApiException(400, "invalid-parameter", "'level' must be debug, info, warning, or error");
      }
    }
    Paging.Query query = Paging.parse(request, true);
    List<Entry> rows = logs.page(query.fetch(), minimum, request.queryParameter("q"));
    ApiRouter.writeJson(response, 200, Paging.render(query, new ArrayList<>(rows), Entry::id, StatusRoutes::toJson));
  }

  private static JsonElement toJson(Entry entry) {
    JsonObject json = new JsonObject();
    json.addProperty("id", entry.id());
    json.add("creation-time", ApiRouter.timestamp(entry.creationTime()));
    json.addProperty("severity", entry.severity().wire());
    json.addProperty("logger", entry.logger());
    json.addProperty("message", entry.message());
    return json;
  }

  private DatabaseSnapshot database() {
    long now = System.currentTimeMillis();
    DatabaseSnapshot cached = cachedDatabase;
    if (cached != null && now - cachedAt < DATABASE_CACHE_MILLIS) {
      return cached;
    }
    DatabaseStatus status = probe.check();
    DatabaseSnapshot fresh = new DatabaseSnapshot(status, status == DatabaseStatus.UP ? probe.activeVersion().orElse(null) : null);
    cachedDatabase = fresh;
    cachedAt = now;
    return fresh;
  }

  /** What one probe run found: whether the database answers, and its active schema version when it does. */
  private record DatabaseSnapshot(DatabaseStatus status, String version) {
  }

  /**
   * Describes a duration with its two largest units, such as {@code 1 day 2 hours}.
   *
   * @param millis the duration in milliseconds
   * @return the text, such as {@code 3 minutes 5 seconds}, or {@code less than a second}
   */
  static String describeUptime(long millis) {
    long seconds = millis / 1000;
    long[] amounts = {seconds / 86_400, seconds % 86_400 / 3_600, seconds % 3_600 / 60, seconds % 60};
    String[] names = {"day", "hour", "minute", "second"};
    List<String> parts = new ArrayList<>();
    for (int index = 0; index < amounts.length; index++) {
      if (parts.isEmpty() ? amounts[index] > 0 : parts.size() == 1 && amounts[index] > 0 && amounts[index - 1] > 0) {
        parts.add(amounts[index] + " " + names[index] + (amounts[index] == 1 ? "" : "s"));
      }
    }
    return parts.isEmpty() ? "less than a second" : String.join(" ", parts);
  }
}
