package com.pellicciotta.hiscores.server;

import com.google.gson.JsonObject;
import com.pellicciotta.support.http.HttpRequestHandler;
import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import java.util.List;
import java.util.function.Consumer;

/**
 * Serves the {@code /api} routes through an {@link ApiRouter}: {@code GET /api}, {@code GET /api/version}, the
 * operations routes of {@link StatusRoutes}, plus the route groups it is given. Every other path under {@code /api} answers a JSON error, so the single-page fallback never
 * answers API calls.
 *
 * <p>Each API request first passes the request policies, in this order: CORS headers, the per-address throttle
 * ({@code 429 too-many-requests} with {@code Retry-After}), the CORS preflight answer, and the client version check
 * ({@code 426 upgrade-required} with {@code Upgrade}). While the server stops, every route except
 * {@code GET /api/status} answers {@code 503 server-stopping}.</p>
 */
public final class ApiHandler implements HttpRequestHandler {
  private final StatusRoutes operations;
  private final CorsPolicy cors;
  private final ClientVersionPolicy clientVersions;
  private final RequestThrottle throttle;
  private final ApiRouter router;

  /**
   * Creates the handler with the request policies of the settings.
   *
   * @param probe the database check that {@code /api/status} reports
   * @param config the settings that hold the CORS origins, the minimum client versions, and the throttle limit
   */
  public ApiHandler(DatabaseProbe probe, ServerConfig config) {
    this(probe, config, null, List.of());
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
    this(config, StatusRoutes.standalone(probe, config), authenticator, routeGroups);
  }

  /**
   * Creates the handler with the request policies of the settings and the given operations routes.
   *
   * @param config the settings that hold the CORS origins, the minimum client versions, and the throttle limit
   * @param operations the status, changelog, shutdown, and log routes
   * @param authenticator identifies the caller of each request, or {@code null} to treat every caller as anonymous
   * @param routeGroups register further routes on the router, such as the sign-in, user, and token routes
   */
  public ApiHandler(ServerConfig config, StatusRoutes operations, Authenticator authenticator,
      List<Consumer<ApiRouter>> routeGroups) {
    this(operations, new CorsPolicy(config.corsAllowedOrigins()), new ClientVersionPolicy(config.minClientVersions()),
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
    this(StatusRoutes.standalone(probe, new ServerConfig(0, "", "", null, java.nio.file.Path.of("."),
        java.nio.file.Path.of("."))), cors, clientVersions, throttle, null, List.of());
  }

  private ApiHandler(StatusRoutes operations, CorsPolicy cors, ClientVersionPolicy clientVersions,
      RequestThrottle throttle, Authenticator authenticator, List<Consumer<ApiRouter>> routeGroups) {
    this.router = new ApiRouter(authenticator);
    this.operations = operations;
    this.cors = cors;
    this.clientVersions = clientVersions;
    this.throttle = throttle;
    router.register("GET", "/api", "Describe the API", List.of(), this::describe);
    router.register("GET", "/api/version", "Get the server version", List.of(), this::version);
    operations.register(router);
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
    if (operations.state() == StatusRoutes.State.STOPPING && !path.equals("/api/status")) {
      ApiRouter.writeError(response, new ApiException(503, "server-stopping", "The server is stopping",
          "Try again when it is back"));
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
}
