package com.pellicciotta.hiscores.server;

import com.google.gson.JsonObject;
import com.pellicciotta.support.http.HttpRequestHandler;
import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Serves the {@code /api} routes through an {@link ApiRouter}: {@code GET /api}, {@code GET /api/version}, and
 * {@code GET /api/status}. Every other path under {@code /api} answers a JSON error, so the single-page fallback never
 * answers API calls.
 */
public final class ApiHandler implements HttpRequestHandler {
  private static final long STATUS_CACHE_MILLIS = 5_000;

  private final DatabaseProbe probe;
  private final ApiRouter router = new ApiRouter();
  private final Instant startTime = Instant.now();
  private volatile DatabaseStatus cachedStatus;
  private volatile long cachedAt;

  /**
   * Creates the handler.
   *
   * @param probe the database check that {@code /api/status} reports
   */
  public ApiHandler(DatabaseProbe probe) {
    this.probe = probe;
    router.register("GET", "/api", "Describe the API", List.of(), this::describe);
    router.register("GET", "/api/version", "Get the server version", List.of(), this::version);
    router.register("GET", "/api/status", "Get the health, uptime, and database status", List.of(), this::status);
  }

  @Override
  public boolean handle(Request request, Response response) {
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
