package com.pellicciotta.hiscores.server;

import com.google.gson.JsonObject;
import com.pellicciotta.support.http.HttpRequestHandler;
import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;

/**
 * Serves the {@code /api} routes through an {@link ApiRouter}: {@code GET /api}, {@code GET /api/version}, and
 * {@code GET /api/status}, plus the route groups it is given. Every other path under {@code /api} answers a JSON error, so the single-page fallback never
 * answers API calls.
 *
 * <p>Each API request first passes the request policies, in this order: CORS headers, the per-address throttle
 * ({@code 429 too-many-requests} with {@code Retry-After}), the CORS preflight answer, and the client version check
 * ({@code 426 upgrade-required} with {@code Upgrade}).</p>
 */
public final class ApiHandler implements HttpRequestHandler {
  private static final long STATUS_CACHE_MILLIS = 5_000;

  private final DatabaseProbe probe;
  private final CorsPolicy cors;
  private final ClientVersionPolicy clientVersions;
  private final RequestThrottle throttle;
  private final ApiRouter router;
  private final Instant startTime = Instant.now();
  private volatile DatabaseStatus cachedStatus;
  private volatile long cachedAt;

  /**
   * Creates the handler with the request policies of the settings.
   *
   * @param probe the database check that {@code /api/status} reports
   * @param config the settings that hold the CORS origins, the minimum client versions, and the throttle limit
   */
  public ApiHandler(DatabaseProbe probe, ServerConfig config) {
    this(probe, config, null, null);
  }

  /**
   * Creates the handler with the request policies of the settings, authenticated callers, and the sign-in routes.
   *
   * @param probe the database check that {@code /api/status} reports
   * @param config the settings that hold the CORS origins, the minimum client versions, and the throttle limit
   * @param authenticator identifies the caller of each request, or {@code null} to treat every caller as anonymous
   * @param routeGroups register further routes on the router, such as the sign-in, user, and token routes
   */
  public ApiHandler(DatabaseProbe probe, ServerConfig config, Authenticator authenticator,
      List<Consumer<ApiRouter>> routeGroups) {
    this(probe, new CorsPolicy(config.corsAllowedOrigins()), new ClientVersionPolicy(config.minClientVersions()),
        new RequestThrottle(config.rateLimitPerMinute(), System::currentTimeMillis), authenticator, routeGroups);
  }

  /**
   * Creates the handler.
   *
   * @param probe the database check that {@code /api/status} reports
   * @param cors the CORS policy
   * @param clientVersions the minimum client versions
   * @param throttle the per-address request limit
   */
  ApiHandler(DatabaseProbe probe, CorsPolicy cors, ClientVersionPolicy clientVersions, RequestThrottle throttle) {
    this(probe, cors, clientVersions, throttle, null, List.of());
  }

  private ApiHandler(DatabaseProbe probe, CorsPolicy cors, ClientVersionPolicy clientVersions,
      RequestThrottle throttle, Authenticator authenticator, List<Consumer<ApiRouter>> routeGroups) {
    this.router = new ApiRouter(authenticator);
    this.probe = probe;
    this.cors = cors;
    this.clientVersions = clientVersions;
    this.throttle = throttle;
    router.register("GET", "/api", "Describe the API", List.of(), this::describe);
    router.register("GET", "/api/version", "Get the server version", List.of(), this::version);
    router.register("GET", "/api/status", "Get the health, uptime, and database status", List.of(), this::status);
    routeGroups.forEach(group -> group.accept(router));
  }

  @Override
  public boolean handle(Request request, Response response) {
    String path = request.getRequestURI();
    if (!path.equals("/api") && !path.startsWith("/api/")) {
      return false;
    }
    cors.applyHeaders(request, response);
    long retryAfter = throttle.check(RequestThrottle.clientAddress(request));
    if (retryAfter > 0) {
      response.setHeader("Retry-After", Long.toString(retryAfter));
      ApiRouter.writeError(response, new ApiException(429, "too-many-requests",
          "Too many requests from this address", "Retry after " + retryAfter + " seconds"));
      return true;
    }
    if (cors.isPreflight(request)) {
      cors.answerPreflight(request, response);
      return true;
    }
    String upgrade = clientVersions.requiredUpgrade(request);
    if (upgrade != null) {
      response.setHeader("Upgrade", upgrade);
      ApiRouter.writeError(response, new ApiException(426, "upgrade-required",
          "This client is too old for the server", "Upgrade to " + upgrade));
      return true;
    }
    return router.dispatch(request, response);
  }

  private void describe(ApiRequest request, Response response) {
    JsonObject body = new JsonObject();
    body.addProperty("version", Info.version());
    body.add("api-end-points", router.describe());
    ApiRouter.writeJson(response, 200, body);
  }

  private void version(ApiRequest request, Response response) {
    JsonObject body = new JsonObject();
    body.addProperty("version", Info.version());
    ApiRouter.writeJson(response, 200, body);
  }

  private void status(ApiRequest request, Response response) {
    DatabaseStatus database = databaseStatus();
    JsonObject databaseJson = new JsonObject();
    databaseJson.addProperty("status", database.wireName());
    JsonObject body = new JsonObject();
    body.addProperty("status", database == DatabaseStatus.UP ? "ok" : "degraded");
    body.addProperty("version", Info.version());
    body.addProperty("uptime-seconds", Duration.between(startTime, Instant.now()).toSeconds());
    body.add("database", databaseJson);
    ApiRouter.writeJson(response, 200, body);
  }

  private DatabaseStatus databaseStatus() {
    long now = System.currentTimeMillis();
    DatabaseStatus cached = cachedStatus;
    if (cached != null && now - cachedAt < STATUS_CACHE_MILLIS) {
      return cached;
    }
    DatabaseStatus fresh = probe.check();
    cachedStatus = fresh;
    cachedAt = now;
    return fresh;
  }
}
