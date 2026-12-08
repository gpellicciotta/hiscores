package com.pellicciotta.hiscores.server;

import com.google.gson.JsonObject;
import com.pellicciotta.support.http.HttpRequestHandler;
import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

/**
 * Serves the {@code /api} routes that exist so far: {@code GET /api/version} and {@code GET /api/status}.
 * Every other path under {@code /api} answers a JSON 404, so the single-page fallback never answers API calls.
 */
public final class ApiHandler implements HttpRequestHandler {
  private static final String API_PREFIX = "/api";
  private static final long STATUS_CACHE_MILLIS = 5_000;

  private final DatabaseProbe probe;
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
  }

  @Override
  public boolean handle(Request request, Response response) throws Exception {
    String path = request.getRequestURI();
    if (!path.equals(API_PREFIX) && !path.startsWith(API_PREFIX + "/")) {
      return false;
    }
    if (!"GET".equalsIgnoreCase(request.getMethod())) {
      writeJson(response, 405, error("method-not-allowed", "Only GET is supported here"));
      return true;
    }
    switch (path) {
      case "/api/version" -> {
        JsonObject body = new JsonObject();
        body.addProperty("version", Info.version());
        writeJson(response, 200, body);
      }
      case "/api/status" -> writeJson(response, 200, status());
      default -> writeJson(response, 404, error("not-found", "No such API route"));
    }
    return true;
  }

  private JsonObject status() {
    DatabaseStatus database = databaseStatus();
    JsonObject databaseJson = new JsonObject();
    databaseJson.addProperty("status", database.wireName());
    JsonObject body = new JsonObject();
    body.addProperty("status", database == DatabaseStatus.UP ? "ok" : "degraded");
    body.addProperty("version", Info.version());
    body.addProperty("uptime-seconds", Duration.between(startTime, Instant.now()).toSeconds());
    body.add("database", databaseJson);
    return body;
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

  private static JsonObject error(String code, String message) {
    JsonObject body = new JsonObject();
    body.addProperty("error", code);
    body.addProperty("message", message);
    return body;
  }

  private static void writeJson(Response response, int status, JsonObject body) throws IOException {
    byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
    response.setStatus(status);
    response.setHeader("Content-Type", "application/json; charset=utf-8");
    response.setHeader("Cache-Control", "no-store");
    response.setContentLength(bytes.length);
    response.getOutputStream().write(bytes);
  }
}
